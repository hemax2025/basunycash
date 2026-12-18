# Payment Tracker (متتبع المدفوعات) — دليل الإعداد والتشغيل خطوة بخطوة

## 1. إعداد مشروع Supabase
1. أنشئ مشروعاً جديداً على [Supabase](https://supabase.com).
2. افتح **SQL Editor** والصق محتوى الملف `supabase/schema.sql` ثم اضغط **Run**.
   - سيتم إنشاء الجداول: `devices`, `source_apps`, `transactions`, `team_members`.
   - سيتم إنشاء الـ View: `daily_summary` مع تفعيل `security_invoker = true`.
   - سيتم تفعيل سياسات الأمان **Row Level Security (RLS)** وتفعيل **Realtime**.
3. من **Authentication → Providers**:
   - فعّل **Email** (كلمة مرور أو Magic Link) و/أو **Phone** (SMS OTP).
4. من **Project Settings → API**:
   - انسخ `Project URL` و`anon public` key فقط (لا تضع `service_role` key في التطبيق أبداً).

## 2. ربط المفاتيح في AI Studio Secrets
1. في لوحة **Secrets** داخل Google AI Studio أضف المتغيرين التاليين:
   - `SUPABASE_URL` = رابط مشروع Supabase الخاص بك
   - `SUPABASE_ANON_KEY` = مفتاح `anon` العام
2. يقوم `Secrets Gradle Plugin` بحقنهما تلقائياً داخل `BuildConfig`.

## 3. إضافة بنوك أو محافظ جديدة بدون تعديل الكود
- افتح جدول `source_apps` في Supabase Table Editor وأضف صفاً جديداً:
  - `package_name`: اسم حزمة التطبيق (مثل `com.cibeg.cibmobile`)
  - `display_name` و `display_name_ar`: اسم البنك/المحفظة
  - `type`: `'wallet'` أو `'bank'` أو `'instapay'`
  - `parser_strategy`: `'generic'` (أو `'vodafone_cash'`, `'nbe_phonecash'`, `'instapay'`)
  - `is_active`: `true`
- سيجلب التطبيق القائمة تلقائياً أثناء المزامنة ويبدأ برصد إشعاراتها فوراً.

## 4. صلاحيات الهاتف في أندرويد (لضمان العمل في الخلفية)
1. **الوصول للإشعارات (Notification Access)**: من الشاشة الإرشادية في التطبيق، فعّل إذن قراءة الإشعارات لـ `Payment Tracker`.
2. **استثناء توفير البطارية (Battery Optimization)**: اختر "غير مقيّد / Unrestricted".
3. **التشغيل التلقائي (Autostart)**:
   - **Xiaomi / MIUI / HyperOS**: الإعدادات ← التطبيقات ← الأذونات ← التشغيل التلقائي.
   - **Oppo / Realme**: مدير الهاتف ← أذونات الخصوصية ← مدير بدء التشغيل.
   - **Samsung**: العناية بالجهاز ← البطارية ← حدود استخدام الخلفية ← التطبيقات التي لا تدخل وضع السكون أبداً.
