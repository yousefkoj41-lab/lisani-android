# رفع حزمة التطبيق وتشغيل بناء APK

المستودع عام: https://github.com/yousefkoj41-lab/lisani-android

## خطوة رفع واحدة
1. افتح المستودع.
2. اضغط Add file ثم Upload files.
3. اختر الملف `Lisani_2_9_Database_Repository.zip` من جهازك.
4. اكتب رسالة Commit مثل `Add Lisani Android Studio source package`.
5. اضغط Commit changes.

## بناء APK على GitHub
بعد رفع الملف:
1. افتح تبويب Actions في المستودع.
2. اختر Build Lisani APK.
3. اضغط Run workflow ثم Run workflow.
4. انتظر نتيجة التشغيل. لا تعتبر APK جاهزًا قبل ظهور علامة نجاح خضراء.
5. افتح تشغيل workflow الناجح، ثم نزّل Artifact باسم `lisani-2.9-build`.

يحتوي الـArtifact على APK debug وحزمة المصدر ZIP.

## تنبيه
هذا الإجراء لا ينشئ APK موقّعًا للنشر على Google Play. ملف debug APK مخصص للاختبار والعرض والتثبيت التجريبي.
