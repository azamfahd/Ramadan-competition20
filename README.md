# 🌙 المسابقة الرمضانية — Ramadan Quiz

تطبيق Android لإدارة مسابقة رمضانية لمدة 30 يومًا بين فريقين، مع 9 فقرات يومية ومحرك نقاط مركزي يعمل بدون إنترنت.

## 📱 المزايا

- **Offline-First**: يعمل بالكامل دون اتصال بالإنترنت.
- **30 يومًا × 9 فقرات**: إدارة متكاملة للجلسات مع استعادة تلقائية عند الانقطاع.
- **الفرق والمتسابقون**: فريقان ثابتان مع ترقيم تلقائي وتعيين القائد.
- **بنك أسئلة مرن**: إضافة يدوية + استيراد CSV/JSON + تقسيم المحاور.
- **محرك نقاط مركزي**: جميع الحركات ذرية (Transactional) مع تراجع فوري.
- **تقارير PDF و Excel**: تصدير تقرير PDF عربي متعدد الصفحات وملف Excel (`.xlsx`) بثلاث أوراق عمل.
- **نسخ احتياطي واستعادة**: نسخ واستعادة لقاعدة البيانات عبر Storage Access Framework.
- **الوضع الليلي**: تلقائي / فاتح / داكن.

## 🏗️ المعمارية والتقنيات

- **Kotlin + Jetpack Compose + Material 3** (دعم RTL + تصميم متجاوب للهواتف والأجهزة اللوحية).
- **Clean Architecture + MVVM** (`domain` / `data` / `presentation`) مع `StateFlow`.
- **Room (v5)** + **DataStore Preferences** + **Coroutines/Flow**.
- **اختبارات شاملة**: اختبارات Unit وRobolectric Compose UI.

## 🔐 البناء والتوقيع التلقائي عبر GitHub Releases

يحتوي المستودع على مسار أتمتة متكامل في `.github/workflows/android-release.yml` يقوم تلقائيًا عند كل رفع/مزامنة (`push` على `main`/`master` أو وسم `v*`) بما يلي:
1. تشغيل جميع الاختبارات (`:app:testDebugUnitTest`).
2. زيادة `versionCode` تلقائيًا (`github.run_number`) وتوليد `versionName` متسلسل لكي يقبل نظام أندرويد التحديث المباشر فوق الإصدارات السابقة.
3. بناء `app-release.apk` و`app-release.aab` مع تفعيل ProGuard/R8 وتقليص الموارد.
4. توقيع الإصدار بمفتاح توقيع **ثابت ودائم** عبر الأسرار التالية في GitHub (أو التوقيع بمفتاح المستودع الثابت تلقائيًا في حال عدم إضافة أسرار الإصدار بعد)، ثم إنشاء/تحديث **GitHub Release** وإرفاق ملفات التطبيق تلقائيًا.

### خطوة واحدة لإعداد التوقيع الدائم في GitHub (مرة واحدة فقط — للنشر النهائي)

1. أنشئ مفتاح التوقيع الدائم محليًا بنفس الاسم المستعار المعتمد في المشروع (`upload`):
   ```bash
   keytool -genkeypair -v \
     -keystore my-upload-key.jks \
     -alias upload \
     -keyalg RSA \
     -keysize 2048 \
     -validity 10000
   ```
   *(احتفظ بملف `my-upload-key.jks` وكلمات المرور في مكان آمن خارج المستودع؛ لا ترفعه أبدًا إلى Git).*

2. حوّل ملف المفتاح إلى نص Base64:
   - **Linux / macOS:** `base64 -w 0 my-upload-key.jks` (أو `base64 -i my-upload-key.jks | tr -d '\n'` على macOS)
   - **Windows PowerShell:** `[Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks"))`

3. في مستودعك على GitHub، افتح **Settings → Secrets and variables → Actions → New repository secret** وأضف الأسرار الثلاثة التالية:
   - `RELEASE_KEYSTORE_BASE64`: النص الناتج من الخطوة السابقة.
   - `STORE_PASSWORD`: كلمة مرور ملف الـ Keystore.
   - `KEY_PASSWORD`: كلمة مرور المفتاح (`upload`).

بعد ذلك، كل تحديث أو مزامنة إلى `main`/`master` أو نشر Tag مثل `v1.0.5` سيولّد إصدارًا جديدًا في صفحة **Releases** بتوقيع مطابق تمامًا للإصدارات السابقة، ما يضمن تثبيت التحديثات بسلاسة دون فقدان بيانات المستخدمين.

## 🚀 البناء المحلي

```bash
# تشغيل الاختبارات
./gradlew :app:testDebugUnitTest

# بناء Debug
./gradlew assembleDebug

# بناء Release موقّع
export KEYSTORE_PATH=/path/to/my-upload-key.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password
./gradlew assembleRelease bundleRelease
```

### مخرجات البناء
- **APK:** `app/build/outputs/apk/release/app-release.apk`
- **AAB:** `app/build/outputs/bundle/release/app-release.aab`

## 📄 الترخيص
هذا المشروع مخصص لإدارة المسابقة الرمضانية. جميع الحقوق محفوظة.
