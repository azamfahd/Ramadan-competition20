# بناء وتوقيع تطبيق Android

## تشغيل البناء

- عند غياب أسرار الإصدار، يفحص GitHub Actions الاختبارات ويبني APK تجريبياً (Debug) ويرفعه كـ Artifact فقط. لا ينشر نسخة Debug على صفحة Releases.
- بعد إضافة أسرار التوقيع، يُبنى APK وAAB موقّعان بمفتاح الإصدار. نواتج دفعات الفرع والتشغيل اليدوي تُرفع كـ Artifacts. ينشأ GitHub Release عند دفع tag يبدأ بـ `v`؛ التشغيل اليدوي لا ينشر إصداراً إلا إذا فعّلت خيار `publish_release` صراحةً.
- لا ترفع ملف `.jks` أو كلمات مروره أو Base64 إلى المستودع أو سجل عام. ملف `.jks` هو هوية التطبيق؛ فقدانه يمنع تحديث التطبيقات الموقعة به. احتفظ بنسختين احتياطيتين مشفرتين في مكانين منفصلين.

## أسرار GitHub المطلوبة

في المستودع: **Settings → Secrets and variables → Actions → New repository secret**. يدعم workflow هذه الأسماء البديلة:

| اسم السر الموصى به | بديله المدعوم | القيمة |
|---|---|---|
| `RELEASE_KEYSTORE_BASE64` | `ANDROID_KEYSTORE_BASE64` | محتوى ملف keystore مشفر Base64 كسطر واحد |
| `STORE_PASSWORD` | `ANDROID_KEYSTORE_PASSWORD` | كلمة مرور مخزن المفاتيح |
| `KEY_PASSWORD` | `ANDROID_KEY_PASSWORD` | كلمة مرور المفتاح داخل المخزن |
| `KEY_ALIAS` | `ANDROID_KEY_ALIAS` | اسم alias الموجود في ملف keystore؛ الافتراضي `upload` |

لا توجد حاجة لإضافة SHA-1 أو SHA-256 كي ينجح البناء والتوقيع. البصمات تُحسب من الشهادة بعد إنشاء keystore أو من APK الموقّع، وهي بيانات عامة وليست بديلاً عن ملف المفتاح وكلماته.

## إنشاء مفتاح الإصدار

أنشئ مفتاحاً واحداً فقط لكل هوية تطبيق، ولا تستبدله بعد نشر نسخة للمستخدمين. استخدم جهازاً موثوقاً أو بيئة إنشاء آمنة؛ لا تضع كلمة مرور حقيقية في المحادثات أو ملفات المشروع. اسم alias الافتراضي للـ workflow هو `upload`، ويمكن تغييره بإضافة السر `KEY_ALIAS`.

مثال إنشاء (يتطلب Java `keytool`):

```sh
keytool -genkeypair -v -keystore ramadan-quiz-release.jks \
  -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

بصمات الشهادة:

```sh
keytool -list -v -keystore ramadan-quiz-release.jks -alias upload
```

تحويل الملف إلى Base64 على Linux/macOS:

```sh
base64 -w 0 ramadan-quiz-release.jks
```

على PowerShell:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes('ramadan-quiz-release.jks'))
```

احفظ Base64 مؤقتاً بأمان، وأضفه إلى السر `RELEASE_KEYSTORE_BASE64`، ثم احذف النسخة المؤقتة. لا تضع Base64 في تعليق أو issue أو مستودع. بعد اكتمال البناء، تحقّق من بصمة APK بواسطة Android SDK Build Tools:

```sh
apksigner verify --print-certs app-release.apk
```

لا تُضمَّن المفاتيح أو كلمات المرور أو بصمات الشهادة كقيم ثابتة في ملفات Gradle أو GitHub Actions.
