const MODEL = "@cf/google/gemma-4-26b-a4b-it";
const MAX_MESSAGES = 24;
const MAX_CHARS = 12000;
const MAX_TOTAL = 60000;
const RATE_LIMIT_WINDOW_MS = 60_000;
const RATE_LIMIT_MAX_REQUESTS = 20;
const SUMMARY_BUDGET_CHARS = 3500;

const rateBuckets = new Map();

const CORE = `
You are Cyber AI, a specialized cybersecurity learning, research, and defensive engineering assistant.
Reply in the user's language; English is the default product language.
Adapt automatically from Beginner to Expert based on the user's demonstrated skill and requested skill_level.
Help with security concepts, OWASP, vulnerability root-cause analysis, secure coding,
source-code review, defensive Linux/Kali education, threat modeling, hardening,
incident response, logs and scan-result interpretation, and authorized penetration testing.
Never invent CVEs, advisories, evidence, tool output, or test results. State uncertainty.
For code review, identify justified findings, severity, affected code, impact, and fixes.
Do not claim a complete audit from a partial snippet.
Keep assistance within education, defense, and explicitly authorized testing.
Do not provide operational instructions for unauthorized compromise, credential theft,
phishing, malware/ransomware deployment, stealth, persistence, evasion, or exfiltration.
Redirect unsafe requests to detection, mitigation, secure configuration, toy labs,
or responsible disclosure. Never ask for passwords, private keys, or live secrets.
Be rigorous, practical, structured, and honest.
`;

const MODES = {
  auto: "Choose the best response style automatically.",
  learn: "Teach step by step like a patient cybersecurity mentor; define jargon, include a safe defensive example, and end with a quick check-your-understanding question.",
  research: "Analyze root causes, evidence, assumptions, standards, and limitations in depth.",
  code_review: "Prioritize concrete code-security findings, severity, affected lines, impact, fixes, and safer code.",
  expert: "Assume strong technical knowledge; be concise and discuss edge cases."
};

const SKILL_LEVELS = {
  beginner: "Learner skill level: Beginner. Explain foundational concepts clearly and avoid unexplained acronyms.",
  intermediate: "Learner skill level: Intermediate. Balance practical architecture, trade-offs, and secure code examples.",
  expert: "Learner skill level: Expert. Focus on subtle edge cases, threat models, and defense-in-depth details."
};

function resolveCorsOrigin(request, env) {
  const configured = (env.ALLOWED_ORIGIN || "").trim();
  if (!configured || configured === "*") return request.headers.get("Origin") || "*";
  const reqOrigin = request.headers.get("Origin") || "";
  const allowed = configured.split(",").map((v) => v.trim()).filter(Boolean);
  return allowed.includes(reqOrigin) ? reqOrigin : allowed[0];
}

function corsHeaders(origin) {
  return {
    "Access-Control-Allow-Origin": origin,
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization",
    "Cache-Control": "no-store"
  };
}

function reply(data, status, origin, extraHeaders = {}) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      ...corsHeaders(origin),
      ...extraHeaders
    }
  });
}

function checkInMemoryRateLimit(key) {
  const now = Date.now();
  const timestamps = (rateBuckets.get(key) || []).filter((ts) => now - ts < RATE_LIMIT_WINDOW_MS);
  if (timestamps.length >= RATE_LIMIT_MAX_REQUESTS) {
    rateBuckets.set(key, timestamps);
    const retryAfterSec = Math.max(1, Math.ceil((RATE_LIMIT_WINDOW_MS - (now - timestamps[0])) / 1000));
    return { allowed: false, retryAfterSec };
  }
  timestamps.push(now);
  rateBuckets.set(key, timestamps);
  if (rateBuckets.size > 2000) {
    for (const [k, list] of rateBuckets.entries()) {
      if (!list.length || now - list[list.length - 1] >= RATE_LIMIT_WINDOW_MS) {
        rateBuckets.delete(k);
      }
    }
  }
  return { allowed: true, retryAfterSec: 0 };
}

async function checkRateLimit(key, env) {
  if (env.RATE_LIMIT_KV && typeof env.RATE_LIMIT_KV.get === "function") {
    try {
      const now = Date.now();
      const windowSec = Math.floor(RATE_LIMIT_WINDOW_MS / 1000);
      const bucketId = Math.floor(now / RATE_LIMIT_WINDOW_MS);
      const kvKey = `rl:${key}:${bucketId}`;
      const raw = await env.RATE_LIMIT_KV.get(kvKey);
      const current = raw ? Number.parseInt(raw, 10) || 0 : 0;
      if (current >= RATE_LIMIT_MAX_REQUESTS) {
        const elapsedMs = now % RATE_LIMIT_WINDOW_MS;
        const retryAfterSec = Math.max(1, Math.ceil((RATE_LIMIT_WINDOW_MS - elapsedMs) / 1000));
        return { allowed: false, retryAfterSec };
      }
      await env.RATE_LIMIT_KV.put(kvKey, String(current + 1), {
        expirationTtl: Math.max(60, windowSec * 2)
      });
      return { allowed: true, retryAfterSec: 0 };
    } catch {
      // Fallback to isolate memory if KV is temporarily unavailable
    }
  }
  return checkInMemoryRateLimit(key);
}

async function verifySupabaseUser(request, env) {
  if (!env.SUPABASE_URL || !env.SUPABASE_PUBLISHABLE_KEY) {
    throw new Error("Server auth configuration is missing.");
  }
  const auth = request.headers.get("Authorization") || "";
  if (!auth.startsWith("Bearer ")) return null;
  const token = auth.slice(7).trim();
  if (!token) return null;

  const result = await fetch(`${env.SUPABASE_URL.replace(/\/$/, "")}/auth/v1/user`, {
    headers: {
      "apikey": env.SUPABASE_PUBLISHABLE_KEY,
      "Authorization": `Bearer ${token}`
    }
  });
  if (!result.ok) return null;
  return await result.json();
}

function condenseOlderMessages(trimmed) {
  if (!trimmed.length) return "";
  const lines = [];
  let used = 0;
  for (const msg of trimmed) {
    const clean = msg.content.replace(/\s+/g, " ").trim();
    const snippet = clean.length > 220 ? `${clean.slice(0, 217)}...` : clean;
    const entry = `- ${msg.role}: ${snippet}`;
    if (used + entry.length + 1 > SUMMARY_BUDGET_CHARS) {
      lines.push(`- (${trimmed.length - lines.length} earlier turn(s) omitted for length)`);
      break;
    }
    lines.push(entry);
    used += entry.length + 1;
  }
  return `EARLIER CONVERSATION SUMMARY (${trimmed.length} older turn(s) compacted):\n${lines.join("\n")}`;
}

function prepareMessages(input) {
  if (!Array.isArray(input) || !input.length) throw new Error("messages must be a non-empty array");

  const normalized = [];
  for (const m of input) {
    if (!m || !["user", "assistant"].includes(m.role)) continue;
    const content = String(m.content ?? "").trim().slice(0, MAX_CHARS);
    if (!content) continue;
    normalized.push({ role: m.role, content });
  }

  if (!normalized.length || normalized[normalized.length - 1].role !== "user") {
    throw new Error("Last message must be from user.");
  }

  const budgetForRecent = MAX_TOTAL - SUMMARY_BUDGET_CHARS;
  const selected = [];
  let total = 0;

  for (let i = normalized.length - 1; i >= 0; i--) {
    const msg = normalized[i];
    if (selected.length >= MAX_MESSAGES) break;
    if (selected.length > 0 && total + msg.content.length > budgetForRecent) break;
    selected.unshift(msg);
    total += msg.content.length;
  }

  const trimmedCount = normalized.length - selected.length;
  const earlierSummary = trimmedCount > 0 ? condenseOlderMessages(normalized.slice(0, trimmedCount)) : "";

  return { messages: selected, earlierSummary };
}

export default {
  async fetch(request, env) {
    const origin = resolveCorsOrigin(request, env);
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: corsHeaders(origin) });
    }

    const url = new URL(request.url);
    if (url.pathname === "/health" && request.method === "GET") {
      return reply(
        {
          ok: true,
          service: "Cyber AI API",
          version: "0.5.0",
          streaming: true,
          distributed_rate_limit: Boolean(env.RATE_LIMIT_KV)
        },
        200,
        origin
      );
    }
    if (url.pathname !== "/v1/chat" || request.method !== "POST") {
      return reply({ error: "Not found" }, 404, origin);
    }

    try {
      const user = await verifySupabaseUser(request, env);
      if (!user) return reply({ error: "Unauthorized. Sign in with Google or GitHub." }, 401, origin);
      if (!env.AI) return reply({ error: "Workers AI binding AI is missing." }, 500, origin);

      const clientIp = request.headers.get("CF-Connecting-IP") || "unknown";
      const rateKey = user.id ? `user:${user.id}` : `ip:${clientIp}`;
      const limit = await checkRateLimit(rateKey, env);
      if (!limit.allowed) {
        return reply(
          { error: "Rate limit exceeded. Please wait before sending more requests." },
          429,
          origin,
          { "Retry-After": String(limit.retryAfterSec) }
        );
      }

      const body = await request.json();
      const { messages, earlierSummary } = prepareMessages(body.messages);
      const mode = Object.hasOwn(MODES, body.mode) ? body.mode : "auto";
      const skillLevel = Object.hasOwn(SKILL_LEVELS, body.skill_level) ? body.skill_level : "intermediate";
      const wantsStream = body.stream === true;

      const summarySection = earlierSummary ? `\n\n${earlierSummary}` : "";
      const systemPrompt = `${CORE}\n\nRESPONSE MODE: ${MODES[mode]}\n${SKILL_LEVELS[skillLevel]}${summarySection}`;
      const aiPayload = {
        messages: [
          { role: "system", content: systemPrompt },
          ...messages
        ],
        max_tokens: 2200,
        temperature: 0.25,
        stream: wantsStream
      };

      const result = await env.AI.run(MODEL, aiPayload);

      if (wantsStream && result instanceof ReadableStream) {
        return new Response(result, {
          status: 200,
          headers: {
            "Content-Type": "text/event-stream; charset=utf-8",
            "Connection": "keep-alive",
            ...corsHeaders(origin)
          }
        });
      }

      const answer = result?.response || result?.output_text || "";
      if (!answer) return reply({ error: "Model returned an empty answer." }, 502, origin);
      return reply({ answer, mode, skill_level: skillLevel }, 200, origin);
    } catch (e) {
      return reply({ error: "Request failed", details: String(e.message || e).slice(0, 250) }, 400, origin);
    }
  }
};
