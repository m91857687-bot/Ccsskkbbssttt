# Cyber AI — مساعد ومعلم الأمن السيبراني

## ما الذي تحتويه هذه النسخة؟
- تسجيل دخول داكن احترافي عبر Google وGitHub (Supabase Auth OAuth + PKCE) مع Deep Link (`com.cyberai.app://login-callback`)، مع خيار **قفل التطبيق بالبصمة أو رمز الجهاز** و**منع لقطات وتسجيل الشاشة (`FLAG_SECURE`)**.
- حفظ المحادثات والرسائل وتقدم التعلم في Supabase (`public.conversations` و`public.messages` و`public.user_learning_progress`) مع سياسات Row Level Security (RLS) لعزل بيانات كل مستخدم عبر `auth.uid()`.
- ذاكرة تخزين مؤقت محلية عبر SQLite مشفّرة بـ **AES-256-GCM عبر Android Keystore** لقراءة المحادثات والرسائل السابقة بدون إنترنت، مع بحث عميق داخل نصوص الرسائل، وخيار مسح الكاش المحلي أو حذف جميع البيانات السحابية والمحلية من الإعدادات.
- **مختبر التعلم التفاعلي (Learning Lab)**: منهج ثنائي اللغة (عربي RTL / إنجليزي) عبر **8 مسارات متدرجة** (الويب OWASP، المصادقة وAPI، تصليب لينكس، الاستجابة للحوادث، أمان تطبيقات أندرويد MASVS، الحاويات وKubernetes، التشفير التطبيقي، وأمن السحابة وCI/CD) مع اختبارات مقيمة ومولّد **التمارين العملية التفاعلية بالذكاء الاصطناعي**.
- **أدوات الفحص الأمني المحلية (Security Tools)** (نصوص وأكواد فقط بدون دعم للصور): فاحص JWT، حاسبة CVSS v3.1، مدقق ترويسات أمان HTTP ومقياس إنتروبيا كلمات المرور، أداة **الترميز والتجزئة** (Base64/Base64URL/URL/Hex وSHA-256/SHA-512/HMAC-SHA256)، ومولّد **Content-Security-Policy** وفاحص الأسرار المحلي.
- محادثة متقدمة تدعم البث المباشر (Streaming)، تثبيت المحادثات المهمة، حفظ الرسائل في المفضلة والفلترة، تعديل وإعادة إرسال الرسالة، حذف رسالة منفردة، إرفاق ملفات النصوص/الأكواد مع إخفاء الأسرار تلقائياً (`SecretRedactor`)، الجداول والروابط القابلة للنقر في Markdown، وزر Stop.
- تعزيز أمان الشبكة (`usesCleartextTraffic="false"` و`MODERN_TLS` ودعم اختياري لـ `WORKER_CERT_PINS` لربط الشهادات) مع Cloudflare Worker يدعم تلخيص السياق الطويل و`RATE_LIMIT_KV` وبناء Release محسّن بـ R8/ProGuard.

## إعداد قاعدة بيانات Supabase
1. افتح **Supabase Dashboard → SQL Editor**.
2. نفّذ محتوى الملف `supabase/schema.sql` بالكامل لإنشاء جداول `conversations` و`messages` و`user_learning_progress` والفهارس والمشغلات (Triggers) وسياسات RLS.

## إعداد مزودي تسجيل الدخول في Supabase
1. افتح **Authentication → Sign In / Providers** وفعّل **Google** و**GitHub**.
2. في Google Provider أدخل Web Client ID وClient Secret من Google Cloud OAuth.
3. في GitHub Provider أدخل Client ID وClient Secret من GitHub OAuth App.
4. افتح **Authentication → URL Configuration → Redirect URLs** وأضف العنوان التالي حرفياً:
   `com.cyberai.app://login-callback`

## إعداد Cloudflare Worker
1. انشر محتوى `cloudflare-worker/src/index.js`.
2. تأكد من وجود AI binding باسم `AI`، ويمكنك اختيارياً ربط Cloudflare KV باسم `RATE_LIMIT_KV`.
3. أضف متغيرات البيئة: `SUPABASE_URL` و`SUPABASE_PUBLISHABLE_KEY`.
4. انشر Worker واختبر `GET /health`.

## إعداد الأسرار وبناء التطبيق
أضف القيم التالية في لوحة **Secrets** داخل AI Studio (أو في GitHub Actions Secrets عند البناء عبر `.github/workflows/build-apk.yml`):
- `SUPABASE_URL`
- `SUPABASE_PUBLISHABLE_KEY`
- `CYBERAI_WORKER_URL`
- `WORKER_CERT_PINS` *(اختياري — بصمات `sha256/...` مفصولة بفاصلة لتثبيت شهادة Worker)*
