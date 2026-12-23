# Cyber AI

Cyber AI is a Kotlin + Jetpack Compose Android cybersecurity learning, research, and defensive engineering assistant backed by Supabase Auth (Google & GitHub OAuth PKCE), Supabase PostgREST with strict Row Level Security (RLS), and a Cloudflare Worker running Gemma 4 (`@cf/google/gemma-4-26b-a4b-it`).

## Key Features
- **Authentication, RLS & Device Lock**: Google and GitHub OAuth PKCE (`com.cyberai.app://login-callback`), strict `auth.uid()` RLS policies across `conversations`, `messages`, and `user_learning_progress`, optional Biometric / Device Credential App Lock, and `FLAG_SECURE` screenshot protection.
- **AES-256-GCM Encrypted Offline Cache**: Automatically caches conversations and messages locally per user encrypted via Android Keystore (`AES/GCM/NoPadding`), supports deep search across message contents, and wipes on sign-out or manual cache clear / full cloud+local data purge.
- **Interactive Learning Lab + AI Drills**: Bilingual (English / Arabic RTL) curriculum across 8 tracks (OWASP Web, Auth & APIs, Linux & Containers/K8s, Incident Response, Android MASVS, Applied Cryptography, and Cloud IAM & CI/CD Supply Chain) with graded quizzes synced to Supabase and skill-calibrated AI Practice Drills.
- **Offline Security Tools Workbench**: Local JWT Inspector, CVSS v3.1 Calculator, HTTP Security Headers & Password Entropy Analyzer, Codec & Hash utility (Base64/Base64URL/URL/Hex, SHA-256, SHA-512, HMAC-SHA256), and CSP Policy Builder & Local Secret Scanner (text & code focused, zero image support).
- **Rich Chat Workspace**: SSE streaming, conversation pinning, message bookmarking & saved-only filter, edit & resend user turns, delete individual messages, code/log file review (`text/*`, JSON, XML, YAML) with automatic local Secret Redaction, Markdown tables, syntax blocks with Copy, and clickable HTTPS links.
- **Hardened Networking & Release Build**: Cleartext traffic disabled (`usesCleartextTraffic="false"`), `MODERN_TLS`, optional `WORKER_CERT_PINS` OkHttp pinning, Cloudflare Worker long-context condensation & `RATE_LIMIT_KV`, and R8 release minification (`proguard-rules.pro`).

## Setup
1. Run `supabase/schema.sql` in your Supabase SQL Editor (creates `conversations`, `messages`, and `user_learning_progress` with RLS).
2. Enable Google and GitHub OAuth providers in Supabase Authentication and add `com.cyberai.app://login-callback` to Redirect URLs.
3. Deploy `cloudflare-worker/src/index.js` with AI binding `AI`, environment variables `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY`, and optionally bind a KV namespace as `RATE_LIMIT_KV`.
4. Configure `SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY`, `CYBERAI_WORKER_URL`, and optionally `WORKER_CERT_PINS` in the AI Studio **Secrets** panel (or `.env` / GitHub Actions secrets).
