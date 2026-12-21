# طريقة نشر مصدر لِساني 2.11

1. افتح: https://github.com/yousefkoj41-lab/lisani-android/upload/main
2. ارفع الملف: `Lisani_2_11_Arabic_Welcome_Teal_Redesign_Android_Studio.zip`
3. اضغط **Commit changes**.
4. افتح: https://github.com/yousefkoj41-lab/lisani-android/actions
5. سيعمل الإجراء `Import Lisani 2.11 Source` تلقائيًا.
6. عند نجاح استيراد المصدر، ستجد الشيفرة قابلة للتصفح في `source/Lisani_2_11/`.
7. يحاول الإجراء أيضًا بناء Debug APK. راجع نتيجة Build وسجلاتها؛ لا يُفترض النجاح قبل ظهور نتيجة خضراء.

هذا الرفع اليدوي الواحد مطلوب لأن تكامل GitHub المتاح يستطيع إضافة وتعديل ملفات نصية وإدارة Git objects، لكنه لا يستطيع نقل ملف ZIP ثنائي من مساحة العمل إلى مستودع GitHub مباشرة.
