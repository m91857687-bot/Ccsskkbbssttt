package com.cyberai.app.data

import com.cyberai.app.model.LearningLesson
import com.cyberai.app.model.LearningTrack
import com.cyberai.app.model.QuizQuestion
import com.cyberai.app.model.SkillLevel

object LearningCurriculum {
    val tracks: List<LearningTrack> = listOf(
        LearningTrack(
            id = "owasp-web",
            titleEn = "OWASP Web Defense",
            titleAr = "دفاعات الويب (OWASP)",
            subtitleEn = "Prevent SQL injection, SSRF, and unsafe server-side input handling.",
            subtitleAr = "منع حقن SQL وهجمات SSRF ومعالجة المدخلات غير الآمنة على الخادم.",
            level = SkillLevel.BEGINNER,
            lessons = listOf(
                LearningLesson(
                    id = "sqli-prevention",
                    trackId = "owasp-web",
                    titleEn = "SQL Injection Prevention",
                    titleAr = "منع ثغرة حقن SQL",
                    summaryEn = "SQL injection happens when untrusted input is concatenated into a query string, allowing attackers to alter query structure. Parameterized queries bind values separately from SQL syntax.",
                    summaryAr = "تحدث ثغرة حقن SQL عند دمج مدخلات المستخدم مباشرة في نص الاستعلام، مما يسمح بتغيير منطق الاستعلام. الاستعلامات المُعامَلة (Parameterized Queries) تفصل البيانات عن أوامر SQL.",
                    keyTakeawaysEn = listOf(
                        "Never build SQL with string concatenation or template interpolation.",
                        "Always use PreparedStatement / bind parameters for user-controlled values.",
                        "Apply least-privilege database roles so the app account cannot drop tables or read system catalogs."
                    ),
                    keyTakeawaysAr = listOf(
                        "لا تبنِ استعلامات SQL عبر دمج النصوص مطلقاً.",
                        "استخدم دائماً PreparedStatement أو المعاملات المرتبطة (Bind Parameters).",
                        "طبّق مبدأ أقل الصلاحيات لحساب قاعدة البيانات المستخدم من التطبيق."
                    ),
                    codeLanguage = "kotlin",
                    vulnerableCode = """
                        // VULNERABLE: direct string interpolation
                        val sql = "SELECT id, email FROM users WHERE email = '${'$'}userInput'"
                        statement.executeQuery(sql)
                    """.trimIndent(),
                    secureCode = """
                        // SECURE: parameterized query binds input as data, not SQL
                        val sql = "SELECT id, email FROM users WHERE email = ?"
                        connection.prepareStatement(sql).use { stmt ->
                            stmt.setString(1, userInput)
                            stmt.executeQuery()
                        }
                    """.trimIndent(),
                    quiz = listOf(
                        QuizQuestion(
                            id = "sqli-q1",
                            promptEn = "Which defense fundamentally stops SQL injection in dynamic data queries?",
                            promptAr = "ما الدفاع الأساسي الذي يمنع ثغرة حقن SQL في الاستعلامات؟",
                            optionsEn = listOf(
                                "Replacing single quotes with spaces using String.replace",
                                "Parameterized queries (PreparedStatement) with bound parameters",
                                "Base64-encoding the input on the client before sending"
                            ),
                            optionsAr = listOf(
                                "حذف علامات التنصيص المفردة عبر String.replace",
                                "استخدام الاستعلامات المُعامَلة (PreparedStatement) مع ربط القيم",
                                "ترميز المدخلات بـ Base64 في تطبيق العميل قبل الإرسال"
                            ),
                            correctIndex = 1,
                            explanationEn = "Parameterized queries send SQL structure and parameter values separately, so the database never parses user input as SQL commands. Client encoding or naive character stripping can be bypassed.",
                            explanationAr = "الاستعلامات المُعامَلة تفصل بنية SQL عن القيم تماماً فلا يفسر محرك قاعدة البيانات المدخلات كأوامر. أما تنظيف الأحرف أو الترميز في الواجهة فيمكن تجاوزه بسهولة."
                        ),
                        QuizQuestion(
                            id = "sqli-q2",
                            promptEn = "When a query requires a dynamic column name for sorting (e.g., ORDER BY), what is safest?",
                            promptAr = "عند الحاجة لتمرير اسم عمود ديناميكي للفرز (ORDER BY)، ما الإجراء الآمن؟",
                            optionsEn = listOf(
                                "Use a strict server-side allowlist mapping keys to known column names",
                                "Pass the column name as a PreparedStatement parameter",
                                "Validate only that the string has no spaces"
                            ),
                            optionsAr = listOf(
                                "استخدام قائمة سماح صارمة (Allowlist) على الخادم لربط المفاتيح بأسماء الأعمدة المعروفة",
                                "تمرير اسم العمود كمعامل داخل PreparedStatement",
                                "التحقق فقط من عدم وجود مسافات في النص"
                            ),
                            correctIndex = 0,
                            explanationEn = "Bind parameters only work for values, not identifiers like column or table names. Mapping an enum/key through an explicit server-side allowlist prevents identifier injection.",
                            explanationAr = "المعاملات المرتبطة لا تعمل مع أسماء الأعمدة أو الجداول، لذا فإن مطابقة القيمة مع قائمة سماح صريحة على الخادم هي الحل الآمن."
                        )
                    ),
                    aiTutorPromptEn = "Teach me SQL injection root causes, edge cases (like dynamic ORDER BY), and how to audit JDBC/PostgREST code safely.",
                    aiTutorPromptAr = "اشرح لي الأسباب الجذرية لثغرة حقن SQL والحالات الخاصة مثل ORDER BY الديناميكي، وكيف أراجع الكود لاكتشافها وإصلاحها."
                ),
                LearningLesson(
                    id = "ssrf-defense",
                    trackId = "owasp-web",
                    titleEn = "SSRF Defense & Metadata Guard",
                    titleAr = "الحماية من SSRF وحماية بيانات السحابة",
                    summaryEn = "Server-Side Request Forgery occurs when an application fetches a user-supplied URL without restricting destinations, exposing internal services and cloud metadata endpoints (169.254.169.254).",
                    summaryAr = "تحدث ثغرة SSRF عندما يجلب الخادم رابطاً يحدده المستخدم دون تقييد الوجهات، مما قد يكشف الخدمات الداخلية أو نقطة بيانات السحابة (169.254.169.254).",
                    keyTakeawaysEn = listOf(
                        "Use an explicit domain allowlist whenever fetching external webhooks or previews.",
                        "Resolve DNS and block loopback (127.0.0.0/8), private RFC1918, and link-local (169.254.0.0/16) IPs.",
                        "Disable HTTP redirects or re-validate every redirect hop before connecting."
                    ),
                    keyTakeawaysAr = listOf(
                        "استخدم قائمة نطاقات مسموحة صريحة (Allowlist) عند جلب الروابط الخارجية.",
                        "افحص عنوان IP بعد حل DNS وامنع عناوين Loopback والشبكات الخاصة وLink-Local.",
                        "عطّل إعادة التوجيه التلقائي (Redirects) أو أعد التحقق من كل وجهة جديدة."
                    ),
                    codeLanguage = "kotlin",
                    vulnerableCode = """
                        // VULNERABLE: fetches arbitrary URL including http://169.254.169.254
                        val url = request.queryParams["target"]!!
                        val body = httpClient.get(url).bodyAsText()
                    """.trimIndent(),
                    secureCode = """
                        // SECURE: allowlist HTTPS hosts and reject private/link-local IPs
                        val uri = URI(targetUrl)
                        require(uri.scheme == "https" && uri.host in ALLOWED_HOSTS)
                        val addrs = InetAddress.getAllByName(uri.host)
                        require(addrs.none { it.isLoopbackAddress || it.isSiteLocalAddress || it.isLinkLocalAddress })
                    """.trimIndent(),
                    quiz = listOf(
                        QuizQuestion(
                            id = "ssrf-q1",
                            promptEn = "Why can checking only the hostname string before an HTTP request still fail against SSRF?",
                            promptAr = "لماذا لا يكفي فحص اسم النطاق نصياً فقط قبل تنفيذ طلب HTTP لمنع SSRF؟",
                            optionsEn = listOf(
                                "HTTP redirects or DNS resolution to internal/link-local IPs can bypass naive string checks",
                                "HTTPS certificates automatically disable firewalls",
                                "URLs cannot contain query parameters"
                            ),
                            optionsAr = listOf(
                                "لأن إعادة التوجيه (Redirects) أو حل DNS لعناوين داخلية قد تتجاوز الفحص النصي البسيط",
                                "لأن شهادات HTTPS تعطل جدار الحماية تلقائياً",
                                "لأن الروابط لا تدعم المعاملات"
                            ),
                            correctIndex = 0,
                            explanationEn = "Attackers can point a public domain to 127.0.0.1 or return a 302 Redirect to 169.254.169.254. Resolving IPs safely and restricting redirects closes those bypasses.",
                            explanationAr = "قد يشير نطاق عام إلى 127.0.0.1 أو يرجع الخادم إعادة توجيه 302 نحو 169.254.169.254، لذا يجب فحص الـ IP المحلول وتقييد التحويلات."
                        )
                    ),
                    aiTutorPromptEn = "Walk me through SSRF attack paths against cloud metadata endpoints, DNS rebinding, and defense-in-depth mitigations.",
                    aiTutorPromptAr = "اشرح لي مسارات هجوم SSRF على نقاط بيانات السحابة وهجمات DNS Rebinding وطرق الدفاع المتعددة الطبقات."
                )
            )
        ),
        LearningTrack(
            id = "auth-rls",
            titleEn = "Auth & Multi-Tenant Security",
            titleAr = "المصادقة وعزل البيانات",
            subtitleEn = "Master JWT validation, OAuth PKCE, and Supabase Row Level Security.",
            subtitleAr = "إتقان التحقق من JWT وOAuth PKCE وسياسات عزل الصفوف RLS.",
            level = SkillLevel.INTERMEDIATE,
            lessons = listOf(
                LearningLesson(
                    id = "jwt-validation",
                    trackId = "auth-rls",
                    titleEn = "JWT Verification Pitfalls",
                    titleAr = "أخطاء التحقق من رموز JWT",
                    summaryEn = "Decoding a JWT payload only reads Base64 JSON—anyone can forge it unless the server cryptographically verifies the signature against a pinned algorithm, issuer, audience, and expiration.",
                    summaryAr = "فك ترميز JWT يقرأ بيانات Base64 فقط؛ يمكن لأي شخص تزويره ما لم يتحقق الخادم من التوقيع التشفيري مع تحديد الخوارزمية والمُصدر والجمهور وتاريخ الانتهاء.",
                    keyTakeawaysEn = listOf(
                        "Never trust jwt.decode() without signature verification.",
                        "Pin allowed signing algorithms (e.g., RS256/ES256) to block alg=none or HMAC/RSA confusion.",
                        "Verify exp, iss, and aud claims on every protected backend endpoint."
                    ),
                    keyTakeawaysAr = listOf(
                        "لا تثق أبداً بـ decode دون التحقق من التوقيع.",
                        "ثبّت الخوارزميات المسموحة لمنع هجوم alg=none أو خلط الخوارزميات.",
                        "تحقق دائماً من الحقول exp وiss وaud في كل نقطة API محمية."
                    ),
                    codeLanguage = "javascript",
                    vulnerableCode = """
                        // VULNERABLE: Base64-decoding payload without verifying signature
                        const payload = JSON.parse(atob(token.split(".")[1]));
                        return payload.sub;
                    """.trimIndent(),
                    secureCode = """
                        // SECURE: verify token with Supabase Auth server or JWKS signature check
                        const res = await fetch(`${'$'}{env.SUPABASE_URL}/auth/v1/user`, {
                          headers: { apikey: env.SUPABASE_PUBLISHABLE_KEY, Authorization: `Bearer ${'$'}{token}` }
                        });
                        if (!res.ok) return null;
                        const user = await res.json();
                    """.trimIndent(),
                    quiz = listOf(
                        QuizQuestion(
                            id = "jwt-q1",
                            promptEn = "What does Base64-decoding the middle section of a JWT prove?",
                            promptAr = "ماذا يثبت فك ترميز القسم الأوسط (Payload) من رمز JWT بـ Base64؟",
                            optionsEn = listOf(
                                "Nothing about authenticity—only signature verification proves the token wasn't forged",
                                "That the token was issued by the trusted server",
                                "That the user session has not expired"
                            ),
                            optionsAr = listOf(
                                "لا يثبت أي موثوقية؛ التحقق من التوقيع وحده يثبت عدم التزوير",
                                "أنه صادر فعلاً من الخادم الموثوق",
                                "أن جلسة المستخدم لم تنتهِ بعد"
                            ),
                            correctIndex = 0,
                            explanationEn = "JWT headers and payloads are simply Base64URL-encoded, not encrypted or authenticated until the cryptographic signature is verified.",
                            explanationAr = "الرأس والمحتوى في JWT مجرد ترميز Base64URL يمكن لأي شخص إنشاؤه؛ التحقق من التوقيع هو ما يثبت سلامته ومصدره."
                        )
                    ),
                    aiTutorPromptEn = "Explain JWT signature verification, JWKS key rotation, and why OAuth PKCE protects mobile apps.",
                    aiTutorPromptAr = "اشرح لي آلية التحقق من تواقيع JWT وتدوير مفاتيح JWKS، ولماذا يحمي OAuth PKCE تطبيقات الهواتف."
                ),
                LearningLesson(
                    id = "rls-isolation",
                    trackId = "auth-rls",
                    titleEn = "Row Level Security (RLS) Isolation",
                    titleAr = "عزل المستخدمين عبر RLS",
                    summaryEn = "In multi-tenant backends, relying on client-side filters like eq('user_id', uid) is insufficient because attackers can call the REST API directly. Database RLS enforces auth.uid() = user_id on every row.",
                    summaryAr = "الاعتماد على فلترة التطبيق فقط غير كافٍ لأن المهاجم يستطيع استدعاء واجهة API مباشرة. سياسات RLS في قاعدة البيانات تفرض مطابقة auth.uid() = user_id على كل صف.",
                    keyTakeawaysEn = listOf(
                        "Enable and FORCE Row Level Security on every user-owned table.",
                        "Verify parent ownership too (e.g., messages must belong to a conversation owned by auth.uid()).",
                        "Never ship service_role keys inside mobile apps or client bundles."
                    ),
                    keyTakeawaysAr = listOf(
                        "فعّل وأجبر RLS على كل جدول يحتوي على بيانات مستخدمين.",
                        "تحقق من ملكية الجدول الأب أيضاً (مثلاً ملكية المحادثة عند قراءة الرسائل أو إضافتها).",
                        "لا تضع مفتاح service_role داخل تطبيق الأندرويد مطلقاً."
                    ),
                    codeLanguage = "sql",
                    vulnerableCode = """
                        -- VULNERABLE: table has RLS disabled; any authenticated token can read all rows
                        create table public.messages (id uuid primary key, user_id uuid, content text);
                    """.trimIndent(),
                    secureCode = """
                        -- SECURE: force RLS and verify ownership on both message and parent conversation
                        alter table public.messages enable row level security;
                        alter table public.messages force row level security;
                        create policy "messages_select_own" on public.messages
                        for select to authenticated
                        using (
                          auth.uid() = user_id and exists (
                            select 1 from public.conversations c
                            where c.id = conversation_id and c.user_id = auth.uid()
                          )
                        );
                    """.trimIndent(),
                    quiz = listOf(
                        QuizQuestion(
                            id = "rls-q1",
                            promptEn = "Why must a mobile app never embed a Supabase service_role key?",
                            promptAr = "لماذا يجب عدم تضمين مفتاح service_role داخل تطبيق الهاتف أبداً؟",
                            optionsEn = listOf(
                                "It bypasses all RLS policies and can be extracted from the compiled APK",
                                "It only works over HTTP instead of HTTPS",
                                "It expires every 5 minutes"
                            ),
                            optionsAr = listOf(
                                "لأنه يتجاوز جميع سياسات RLS ويمكن استخراجه من ملف APK بسهولة",
                                "لأنه يعمل فقط عبر HTTP وليس HTTPS",
                                "لأنه تنتهي صلاحيته كل 5 دقائق"
                            ),
                            correctIndex = 0,
                            explanationEn = "Any secret embedded in a client APK can be reverse-engineered. A service_role key bypasses Row Level Security completely.",
                            explanationAr = "أي مفتاح داخل التطبيق يمكن استخراجه بالهندسة العكسية، ومفتاح service_role يتجاوز سياسات RLS بالكامل."
                        )
                    ),
                    aiTutorPromptEn = "Review how PostgreSQL RLS policies prevent IDOR (Broken Object Level Authorization) and common RLS misconfigurations.",
                    aiTutorPromptAr = "اشرح لي كيف تمنع سياسات PostgreSQL RLS ثغرات IDOR وما الأخطاء الشائعة عند كتابة سياسات RLS."
                )
            )
        ),
        LearningTrack(
            id = "linux-hardening",
            titleEn = "Linux & Container Hardening",
            titleAr = "تصليب لينكس والحاويات",
            subtitleEn = "Lock down SSH, host firewalls, systemd services, and Docker containers.",
            subtitleAr = "تأمين SSH وجدار الحماية وخدمات systemd وحاويات Docker.",
            level = SkillLevel.INTERMEDIATE,
            lessons = listOf(
                LearningLesson(
                    id = "ssh-ufw",
                    trackId = "linux-hardening",
                    titleEn = "SSH & Host Firewall Hardening",
                    titleAr = "تأمين SSH وجدار الحماية",
                    summaryEn = "Public servers face automated credential stuffing within minutes. Disabling root and password logins in sshd_config alongside a default-deny UFW policy eliminates most automated exposure.",
                    summaryAr = "تتعرض الخوادم العامة لمحاولات تخمين كلمات المرور خلال دقائق. تعطيل دخول root وكلمات المرور في sshd_config مع سياسة منع افتراضية في UFW يغلق معظم هذا الهجوم.",
                    keyTakeawaysEn = listOf(
                        "Set PermitRootLogin no and PasswordAuthentication no after verifying SSH key login.",
                        "Enable ufw default deny incoming and allow only required ports (e.g., 22/tcp, 443/tcp).",
                        "Validate sshd syntax with sshd -t before reloading the daemon."
                    ),
                    keyTakeawaysAr = listOf(
                        "فعّل PermitRootLogin no وPasswordAuthentication no بعد التأكد من عمل مفاتيح SSH.",
                        "اضبط UFW على رفض جميع الاتصالات الواردة افتراضياً وافتح المنافذ الضرورية فقط.",
                        "تحقق من صحة ملف الإعدادات عبر sshd -t قبل إعادة تحميل الخدمة."
                    ),
                    codeLanguage = "bash",
                    vulnerableCode = """
                        # RISKY DEFAULT: root password login exposed on all interfaces
                        PermitRootLogin yes
                        PasswordAuthentication yes
                    """.trimIndent(),
                    secureCode = """
                        # HARDENED /etc/ssh/sshd_config.d/99-hardening.conf
                        PermitRootLogin no
                        PasswordAuthentication no
                        PubkeyAuthentication yes
                        MaxAuthTries 3
                        # Verify config before reload:
                        sudo sshd -t && sudo systemctl reload ssh
                    """.trimIndent(),
                    quiz = listOf(
                        QuizQuestion(
                            id = "ssh-q1",
                            promptEn = "Which command safely verifies sshd configuration syntax before reloading SSH?",
                            promptAr = "ما الأمر الذي يتحقق من صحة إعدادات sshd قبل إعادة تحميل الخدمة لتجنب انقطاع الاتصال؟",
                            optionsEn = listOf("sudo sshd -t", "sudo rm -rf /etc/ssh/*", "sudo ufw reset"),
                            optionsAr = listOf("sudo sshd -t", "sudo rm -rf /etc/ssh/*", "sudo ufw reset"),
                            correctIndex = 0,
                            explanationEn = "sshd -t tests configuration file syntax and key permissions without restarting the running daemon.",
                            explanationAr = "الأمر sshd -t يفحص صحة ملف الإعدادات وصلاحيات المفاتيح دون إعادة تشغيل الخدمة الحالية."
                        )
                    ),
                    aiTutorPromptEn = "Give me a complete Linux server hardening checklist covering SSH, UFW, fail2ban, and systemd service sandboxing.",
                    aiTutorPromptAr = "أعطني قائمة فحص متكاملة لتصليب خادم Linux تشمل SSH وUFW وfail2ban وعزل خدمات systemd."
                ),
                LearningLesson(
                    id = "container-least-privilege",
                    trackId = "linux-hardening",
                    titleEn = "Least-Privilege Containers",
                    titleAr = "تشغيل الحاويات بأقل صلاحيات",
                    summaryEn = "Running containers as UID 0 with full Linux capabilities widens container escape impact. Drop capabilities, use a non-root user, and keep root filesystems read-only where possible.",
                    summaryAr = "تشغيل الحاوية بصلاحيات root وكامل قدرات Linux يضاعف خطر الاختراق. يجب إسقاط الصلاحيات واستخدام مستخدم غير root ونظام ملفات للقراءة فقط قدر الإمكان.",
                    keyTakeawaysEn = listOf(
                        "Create a dedicated non-root USER inside your Dockerfile.",
                        "Drop all capabilities (--cap-drop=ALL) and forbid privilege escalation (no-new-privileges).",
                        "Never mount /var/run/docker.sock into untrusted application containers."
                    ),
                    keyTakeawaysAr = listOf(
                        "أنشئ مستخدماً مخصصاً غير root داخل Dockerfile.",
                        "أسقط جميع الصلاحيات (--cap-drop=ALL) وامنع رفع الامتيازات.",
                        "لا تربط /var/run/docker.sock داخل حاويات التطبيقات."
                    ),
                    codeLanguage = "yaml",
                    vulnerableCode = """
                        # RISKY: privileged root container with Docker socket mounted
                        services:
                          api:
                            image: node:22
                            privileged: true
                            volumes:
                              - /var/run/docker.sock:/var/run/docker.sock
                    """.trimIndent(),
                    secureCode = """
                        # HARDENED: non-root, dropped capabilities, read-only rootfs
                        services:
                          api:
                            image: node:22-alpine
                            user: "10001:10001"
                            read_only: true
                            cap_drop:
                              - ALL
                            security_opt:
                              - no-new-privileges:true
                    """.trimIndent(),
                    quiz = listOf(
                        QuizQuestion(
                            id = "docker-q1",
                            promptEn = "Why is mounting /var/run/docker.sock inside a web app container dangerous?",
                            promptAr = "لماذا يُعد ربط /var/run/docker.sock داخل حاوية تطبيق ويب أمراً بالغ الخطورة؟",
                            optionsEn = listOf(
                                "Anyone compromising the container can control the host Docker daemon as root",
                                "It prevents the container from using DNS",
                                "It slows down static file caching"
                            ),
                            optionsAr = listOf(
                                "لأن أي اختراق للتطبيق يمنح المهاجم تحكماً كاملاً بمحرك Docker على الخادم بصلاحية root",
                                "لأنه يمنع الحاوية من استخدام DNS",
                                "لأنه يبطئ تخزين الملفات الثابتة"
                            ),
                            correctIndex = 0,
                            explanationEn = "The Docker socket grants full control over host containers, volumes, and root filesystems—effectively equivalent to host root access.",
                            explanationAr = "مقبس Docker يمنح تحكماً كاملاً بالحاويات والمجلدات على الخادم المضيف، وهو ما يعادل صلاحيات root على النظام."
                        )
                    ),
                    aiTutorPromptEn = "Show me how to audit a Dockerfile and docker-compose.yml for container escape risks and least-privilege hardening.",
                    aiTutorPromptAr = "اشرح لي كيفية مراجعة Dockerfile وdocker-compose.yml لاكتشاف مخاطر الصلاحيات الزائدة وتأمين الحاويات."
                )
            )
        ),
        LearningTrack(
            id = "incident-logs",
            titleEn = "Incident Response & Log Analysis",
            titleAr = "الاستجابة للحوادث وتحليل السجلات",
            subtitleEn = "Spot brute-force waves, web probing, and triage suspicious events.",
            subtitleAr = "اكتشاف موجات التخمين وفحص الثغرات في السجلات والتعامل مع الحوادث.",
            level = SkillLevel.EXPERT,
            lessons = listOf(
                LearningLesson(
                    id = "auth-log-triage",
                    trackId = "incident-logs",
                    titleEn = "SSH Auth Log Triage",
                    titleAr = "تحليل سجلات مصادقة SSH",
                    summaryEn = "In /var/log/auth.log, thousands of Failed password lines are background noise—until an Accepted password or new sudo/useradd line follows from an unexpected IP.",
                    summaryAr = "في سجلات auth.log، آلاف محاولات الفشل هي ضوضاء معتادة، لكن الخطر الحقيقي يبدأ عند ظهور دخول ناجح (Accepted) أو إنشاء مستخدم من عنوان غير متوقع.",
                    keyTakeawaysEn = listOf(
                        "Always correlate failed brute-force bursts with any Accepted login from the same subnet/IP.",
                        "Inspect /etc/passwd, authorized_keys, cron jobs, and active sessions (who / ss -tulpn) during triage.",
                        "Preserve logs before rotating or blocking so forensic timelines stay intact."
                    ),
                    keyTakeawaysAr = listOf(
                        "اربط دائماً بين محاولات الفشل المتكررة وأي تسجيل دخول ناجح من نفس المصدر.",
                        "افحص authorized_keys والمهام المجدولة cron والجلسات النشطة عند الاشتباه.",
                        "احفظ نسخة من السجلات قبل الاحتواء للحفاظ على التسلسل الزمني للتحقيق."
                    ),
                    codeLanguage = "bash",
                    vulnerableCode = """
                        # Sample auth.log excerpt to triage:
                        Dec 23 04:11:02 srv sshd[912]: Failed password for invalid user admin from 203.0.113.45 port 55210
                        Dec 23 04:11:09 srv sshd[919]: Accepted password for deploy from 203.0.113.45 port 55244
                        Dec 23 04:11:41 srv sudo: deploy : TTY=pts/1 ; COMMAND=/usr/bin/bash
                    """.trimIndent(),
                    secureCode = """
                        # Defensive triage commands (read-only evidence first):
                        grep -E "Accepted|Failed password|sudo:" /var/log/auth.log | tail -n 50
                        last -n 20
                        sudo ss -tulpn
                    """.trimIndent(),
                    quiz = listOf(
                        QuizQuestion(
                            id = "log-q1",
                            promptEn = "In the auth.log excerpt above, which event indicates an active compromise rather than blocked noise?",
                            promptAr = "في مقتطف auth.log أعلاه، أي حدث يدل على اختراق فعلي يستدعي الاستجابة الفورية؟",
                            optionsEn = listOf(
                                "Accepted password for deploy followed by sudo bash from 203.0.113.45",
                                "Failed password for invalid user admin",
                                "The sshd process ID changing between connections"
                            ),
                            optionsAr = listOf(
                                "نجاح الدخول (Accepted password) للمستخدم deploy ثم تنفيذ sudo bash من نفس IP",
                                "فشل كلمة المرور للمستخدم الوهمي admin",
                                "تغير رقم العملية (PID) لـ sshd بين الاتصالات"
                            ),
                            correctIndex = 0,
                            explanationEn = "An Accepted login from the brute-forcing IP followed by an interactive sudo shell confirms unauthorized access and requires immediate containment and credential rotation.",
                            explanationAr = "نجاح الدخول من نفس الـ IP الذي كان ينفذ التخمين متبوعاً بفتح صدفة sudo يؤكد نجاح الوصول غير المصرح به ويتطلب عزلاً فورياً وتدوير المفاتيح."
                        )
                    ),
                    aiTutorPromptEn = "Walk me through a structured Blue Team incident response playbook when an unauthorized SSH login is detected.",
                    aiTutorPromptAr = "اشرح لي خطة استجابة للحوادث خطوة بخطوة (Playbook) عند اكتشاف دخول SSH غير مصرح به."
                )
            )
        ),
        LearningTrack(
            id = "mobile-masvs",
            titleEn = "Android & Mobile Security (MASVS)",
            titleAr = "أمن تطبيقات أندرويد (OWASP MASVS)",
            subtitleEn = "Harden WebViews, exported components, and Android Keystore secrets.",
            subtitleAr = "تصليب مكونات WebView والمكونات المصدرة وحماية مفاتيح Android Keystore.",
            level = SkillLevel.INTERMEDIATE,
            lessons = listOf(
                LearningLesson(
                    id = "android-webview-ipc",
                    trackId = "mobile-masvs",
                    titleEn = "Hardening WebView & Exported Components",
                    titleAr = "تأمين WebView والمكونات المصدرة (IPC)",
                    summaryEn = "Untrusted URLs loaded in an overly permissive WebView or exported Activity/Service without permission checks allow malicious apps to steal tokens or execute unintended actions.",
                    summaryAr = "تحميل روابط غير موثوقة في WebView بصلاحيات واسعة أو تصدير مكونات (exported=true) دون تحقق يسمح لتطبيقات خبيثة بالوصول لبيانات حساسة.",
                    keyTakeawaysEn = listOf(
                        "Disable file:// access and universal file access in WebView settings.",
                        "Restrict WebView navigation to an explicit HTTPS host allowlist.",
                        "Set android:exported=\"false\" on internal Activities, Services, and Receivers."
                    ),
                    keyTakeawaysAr = listOf(
                        "عطّل الوصول إلى file:// والملفات المحلية داخل إعدادات WebView.",
                        "قيّد التنقل داخل WebView بقائمة نطاقات HTTPS موثوقة فقط.",
                        "اضبط android:exported=\"false\" على المكونات الداخلية غير المخصصة للتطبيقات الأخرى."
                    ),
                    codeLanguage = "kotlin",
                    vulnerableCode = """
                        // VULNERABLE: unrestricted JS + file access on arbitrary URL
                        webView.settings.javaScriptEnabled = true
                        webView.settings.allowFileAccess = true
                        webView.loadUrl(intent.getStringExtra("url") ?: "")
                    """.trimIndent(),
                    secureCode = """
                        // SECURE: least-privilege WebView + explicit HTTPS allowlist
                        val target = Uri.parse(rawUrl)
                        require(target.scheme == "https" && target.host in allowedHosts)
                        webView.settings.apply {
                            javaScriptEnabled = false
                            allowFileAccess = false
                            allowContentAccess = false
                        }
                        webView.loadUrl(target.toString())
                    """.trimIndent(),
                    quiz = listOf(
                        QuizQuestion(
                            id = "masvs-q1",
                            promptEn = "Which setting prevents a WebView from reading local application files via file:// URLs?",
                            promptAr = "ما الإعداد الذي يمنع WebView من قراءة ملفات التطبيق عبر روابط file://؟",
                            optionsEn = listOf(
                                "allowFileAccess = false",
                                "javaScriptEnabled = true",
                                "domStorageEnabled = true"
                            ),
                            optionsAr = listOf(
                                "تعيين allowFileAccess = false",
                                "تفعيل javaScriptEnabled = true",
                                "تفعيل domStorageEnabled = true"
                            ),
                            correctIndex = 0,
                            explanationEn = "Disabling allowFileAccess and allowContentAccess stops local file URI traversal inside WebView.",
                            explanationAr = "تعطيل allowFileAccess وallowContentAccess يمنع الوصول إلى الملفات المحلية عبر WebView."
                        )
                    ),
                    aiTutorPromptEn = "Explain OWASP MASVS checks for Android WebView, deep links, and Keystore key protection.",
                    aiTutorPromptAr = "اشرح لي أهم فحوصات OWASP MASVS لتأمين WebView والروابط العميقة (Deep Links) وAndroid Keystore."
                )
            )
        ),
        LearningTrack(
            id = "containers-k8s",
            titleEn = "Docker & Kubernetes Hardening",
            titleAr = "تأمين الحاويات وKubernetes",
            subtitleEn = "Run rootless containers, drop Linux capabilities, and enforce pod security.",
            subtitleAr = "تشغيل الحاويات بدون صلاحيات root وتقليص صلاحيات النواة وتطبيق Pod Security.",
            level = SkillLevel.INTERMEDIATE,
            lessons = listOf(
                LearningLesson(
                    id = "k8s-pod-security",
                    trackId = "containers-k8s",
                    titleEn = "Least-Privilege Container SecurityContext",
                    titleAr = "تطبيق مبدأ أقل الصلاحيات في الحاويات",
                    summaryEn = "Running containers as root with writable root filesystems and default capabilities increases container-escape blast radius if an app process is compromised.",
                    summaryAr = "تشغيل الحاويات كمستخدم root مع نظام ملفات قابل للكتابة يوسّع أثر أي اختراق لعملية التطبيق داخل الحاوية.",
                    keyTakeawaysEn = listOf(
                        "Always set runAsNonRoot: true and allowPrivilegeEscalation: false.",
                        "Drop ALL Linux capabilities and add back only what is strictly required.",
                        "Use readOnlyRootFilesystem: true with explicit tmpfs mounts for scratch data."
                    ),
                    keyTakeawaysAr = listOf(
                        "فعّل دائماً runAsNonRoot: true وامنع allowPrivilegeEscalation: false.",
                        "احذف جميع صلاحيات Linux (drop: [ALL]) ولا تضف إلا الضروري.",
                        "استخدم readOnlyRootFilesystem: true لمنع تعديل ملفات النظام داخل الحاوية."
                    ),
                    codeLanguage = "yaml",
                    vulnerableCode = """
                        # VULNERABLE: privileged root container with writable rootfs
                        securityContext:
                          privileged: true
                          runAsUser: 0
                    """.trimIndent(),
                    secureCode = """
                        # SECURE: hardened non-root container context
                        securityContext:
                          runAsNonRoot: true
                          runAsUser: 10001
                          allowPrivilegeEscalation: false
                          readOnlyRootFilesystem: true
                          capabilities:
                            drop: ["ALL"]
                    """.trimIndent(),
                    quiz = listOf(
                        QuizQuestion(
                            id = "k8s-q1",
                            promptEn = "Why is dropping ALL capabilities and setting readOnlyRootFilesystem: true recommended?",
                            promptAr = "لماذا يُنصح بحذف جميع Capabilities وتفعيل readOnlyRootFilesystem: true؟",
                            optionsEn = listOf(
                                "It limits post-exploitation impact and stops attackers from modifying binaries on disk",
                                "It automatically encrypts all Kubernetes Secrets in etcd",
                                "It disables TLS verification between pods"
                            ),
                            optionsAr = listOf(
                                "يحد من أثر ما بعد الاختراق ويمنع المهاجم من تعديل ملفات النظام التنفيذية",
                                "يقوم بتشفير جميع Kubernetes Secrets تلقائياً",
                                "يعطّل التحقق من TLS بين الـ Pods"
                            ),
                            correctIndex = 0,
                            explanationEn = "Dropping capabilities removes kernel privileges, and a read-only rootfs prevents dropping persistent tools or tampering with executables.",
                            explanationAr = "حذف الصلاحيات يقلص نفوذ النواة ونظام الملفات للقراءة فقط يمنع زرع أو تعديل الأدوات داخل الحاوية."
                        )
                    ),
                    aiTutorPromptEn = "Review Kubernetes Pod Security Standards (Restricted) and how to harden a Dockerfile for production.",
                    aiTutorPromptAr = "اشرح لي معايير أمان Pods المقيدة (Restricted) وكيفية تصليب Dockerfile لبيئة الإنتاج."
                )
            )
        ),
        LearningTrack(
            id = "applied-crypto",
            titleEn = "Applied Cryptography Pitfalls",
            titleAr = "أخطاء التشفير التطبيقي",
            subtitleEn = "Avoid ECB mode, static IVs, and fast hashes for passwords.",
            subtitleAr = "تجنب نمط ECB وتكرار IV واستخدام خوارزميات التجزئة السريعة لكلمات المرور.",
            level = SkillLevel.INTERMEDIATE,
            lessons = listOf(
                LearningLesson(
                    id = "aes-gcm-and-passwords",
                    trackId = "applied-crypto",
                    titleEn = "Authenticated Encryption (AES-GCM) & Password Hashing",
                    titleAr = "التشفير الموثّق (AES-GCM) وتجزئة كلمات المرور",
                    summaryEn = "Reusing a nonce/IV in AES-GCM breaks confidentiality and tag integrity completely, while hashing passwords with plain SHA-256 lets GPUs crack them at billions of guesses per second.",
                    summaryAr = "إعادة استخدام IV/Nonce في AES-GCM يدمر السرية والموثوقية، كما أن تجزئة كلمات المرور بـ SHA-256 فقط تسهل كسرها بسرعة فائقة.",
                    keyTakeawaysEn = listOf(
                        "Use AES-GCM with a fresh cryptographically random 12-byte IV per encryption.",
                        "Never use AES/ECB mode — identical plaintext blocks produce identical ciphertext.",
                        "Use Argon2id (or bcrypt/scrypt) with unique salts for password storage."
                    ),
                    keyTakeawaysAr = listOf(
                        "استخدم AES-GCM مع متجه عشوائي (IV) بحجم 12 بايت جديد لكل عملية تشفير.",
                        "لا تستخدم AES/ECB مطلقاً لأنه يكشف أنماط البيانات المتطابقة.",
                        "استخدم Argon2id أو bcrypt مع ملح (Salt) فريد لتخزين كلمات المرور."
                    ),
                    codeLanguage = "kotlin",
                    vulnerableCode = """
                        // VULNERABLE: static IV reused across encryptions
                        val staticIv = ByteArray(12) { 0 }
                        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, staticIv))
                    """.trimIndent(),
                    secureCode = """
                        // SECURE: fresh CSPRNG 12-byte IV prepended to ciphertext
                        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
                        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
                        val ciphertext = cipher.doFinal(plaintext)
                    """.trimIndent(),
                    quiz = listOf(
                        QuizQuestion(
                            id = "crypto-q1",
                            promptEn = "What happens if the same 12-byte IV is reused with the same key in AES-GCM?",
                            promptAr = "ماذا يحدث عند إعادة استخدام نفس IV (12 بايت) مع نفس المفتاح في AES-GCM؟",
                            optionsEn = listOf(
                                "Attackers can recover XOR of plaintexts and forge authentication tags",
                                "Only performance degrades slightly",
                                "AES-GCM automatically switches to CBC mode"
                            ),
                            optionsAr = listOf(
                                "يمكن للمهاجم استخراج الفرق بين النصوص المشفرة وتزوير وسم التحقق (Auth Tag)",
                                "ينخفض الأداء قليلاً فقط دون أثر أمني",
                                "يتحول AES-GCM تلقائياً إلى وضع CBC"
                            ),
                            correctIndex = 0,
                            explanationEn = "AES-GCM is a stream-cipher construction (CTR + GHASH); nonce reuse leaks keystream XOR and compromises GHASH key recovery.",
                            explanationAr = "يعتمد AES-GCM على دفق مفتاح (CTR + GHASH)، وتكرار الـ IV يكشف دفق التشفير ويتيح تزوير التوثيق."
                        )
                    ),
                    aiTutorPromptEn = "Explain why AES-GCM nonce uniqueness matters, how Argon2id works, and common Android Keystore crypto mistakes.",
                    aiTutorPromptAr = "اشرح لي أهمية تفرد IV في AES-GCM، وكيف يعمل Argon2id، وأشهر أخطاء التشفير في تطبيقات أندرويد."
                )
            )
        ),
        LearningTrack(
            id = "cloud-cicd",
            titleEn = "Cloud IAM & CI/CD Supply Chain",
            titleAr = "أمن السحابة وسلاسل الإمداد CI/CD",
            subtitleEn = "Pin third-party actions by commit SHA, prefer OIDC, and lock down IAM.",
            subtitleAr = "تثبيت خطوات CI/CD ببصمة SHA، واستخدام OIDC، وتطبيق أقل صلاحيات IAM.",
            level = SkillLevel.EXPERT,
            lessons = listOf(
                LearningLesson(
                    id = "cicd-supply-chain",
                    trackId = "cloud-cicd",
                    titleEn = "Pinning CI Actions & Least-Privilege OIDC",
                    titleAr = "تثبيت إضافات CI/CD واستخدام OIDC الآمن",
                    summaryEn = "Using mutable version tags like @v4 in CI workflows exposes builds if an upstream tag is hijacked, and broad GITHUB_TOKEN permissions enable lateral repository tampering.",
                    summaryAr = "استخدام وسوم قابلة للتغيير مثل @v4 في GitHub Actions يعرّض البناء لخطر اختراق المستودع المصدر، كما أن الصلاحيات الواسعة لـ GITHUB_TOKEN تزيد مخاطر العبث بالكود.",
                    keyTakeawaysEn = listOf(
                        "Pin third-party GitHub Actions to full 40-character commit SHAs.",
                        "Set explicit minimal workflow permissions (e.g., contents: read).",
                        "Use short-lived OIDC tokens instead of static long-lived cloud IAM keys."
                    ),
                    keyTakeawaysAr = listOf(
                        "ثبّت إضافات الطرف الثالث في GitHub Actions عبر بصمة الـ Commit SHA الكاملة.",
                        "حدّد صلاحيات الـ Workflow بوضوح على الحد الأدنى (مثل contents: read).",
                        "استبدل مفاتيح السحابة الدائمة برموز OIDC مؤقتة قصيرة العمر."
                    ),
                    codeLanguage = "yaml",
                    vulnerableCode = """
                        # VULNERABLE: default write permissions + mutable tag
                        jobs:
                          build:
                            runs-on: ubuntu-latest
                            steps:
                              - uses: actions/checkout@v4
                    """.trimIndent(),
                    secureCode = """
                        # SECURE: least-privilege token + immutable commit SHA pin
                        permissions:
                          contents: read
                        jobs:
                          build:
                            runs-on: ubuntu-latest
                            steps:
                              - uses: actions/checkout@11bd71901bbe5b1630ceea73d27597364c9af683
                    """.trimIndent(),
                    quiz = listOf(
                        QuizQuestion(
                            id = "cicd-q1",
                            promptEn = "Why should third-party GitHub Actions be pinned to a full commit SHA rather than @v4?",
                            promptAr = "لماذا يُفضّل تثبيت إضافات GitHub Actions ببصمة SHA الكاملة بدلاً من @v4؟",
                            optionsEn = listOf(
                                "Tags are mutable and can be moved to malicious code; a commit SHA is immutable",
                                "Commit SHAs bypass GitHub Actions runner limits",
                                "Tags cannot access workflow secrets"
                            ),
                            optionsAr = listOf(
                                "الوسوم قابلة للتعديل ويمكن توجيهها لكود خبيث، بينما SHA ثابت وغير قابل للتغيير",
                                "بصمة SHA تتجاوز حدود وقت التشغيل",
                                "الوسوم لا تملك صلاحية قراءة الأسرار"
                            ),
                            correctIndex = 0,
                            explanationEn = "Git tags can be force-pushed by a compromised maintainer or repo; full SHA pinning guarantees exact code integrity.",
                            explanationAr = "يمكن تعديل وسوم Git بعد الاختراق، أما بصمة SHA الكاملة فتضمن مطابقة الكود تماماً دون تغيير."
                        )
                    ),
                    aiTutorPromptEn = "Explain CI/CD supply-chain attacks, pull_request_target pitfalls, and how to design least-privilege cloud IAM with OIDC.",
                    aiTutorPromptAr = "اشرح لي هجمات سلاسل إمداد CI/CD ومخاطر pull_request_target وكيفية تصميم صلاحيات IAM بأقل امتيازات عبر OIDC."
                )
            )
        )
    )

    fun findLesson(lessonId: String): LearningLesson? =
        tracks.asSequence().flatMap { it.lessons.asSequence() }.firstOrNull { it.id == lessonId }
}
