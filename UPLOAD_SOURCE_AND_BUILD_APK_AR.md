# خطوة واحدة لرفع مصدر لِساني وإنتاج APK

المستودع العام:
https://github.com/yousefkoj41-lab/lisani-android

## المطلوب مرة واحدة فقط
1. نزّل ملف `Lisani_2_9_Database_Repository.zip` الذي أرسله لك ChatGPT.
2. افتح صفحة المستودع أعلاه.
3. اضغط **Add file → Upload files**.
4. اسحب ملف ZIP إلى الصفحة.
5. اضغط **Commit changes**.

## ماذا يحدث بعد ذلك؟
سيبدأ GitHub Actions تلقائيًا:
- يفك حزمة Android Studio.
- يثبت JDK وAndroid SDK.
- يشغّل `assembleDebug`.
- إذا نجح البناء، ينشر Release عامًا يحتوي على APK وحزمة مصدر Android Studio.

صفحة التحميل بعد نجاح أول Build:
https://github.com/yousefkoj41-lab/lisani-android/releases/latest

## ملاحظة
لا يوجد APK منشور قبل نجاح البناء. إذا فشل GitHub Actions، افتح تبويب **Actions** وراجع رسالة الخطأ؛ لا تعتبر الملف جاهزًا قبل نجاح البناء وتجربته على هاتف.
