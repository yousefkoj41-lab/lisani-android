# الإصلاحات في Lisani 2.8

1. تصحيح استيراد `Normalizer` من `android.text.Normalizer` إلى `java.text.Normalizer`.
2. تحديث رقم إصدار التطبيق إلى 2.8 مع إبقاء `applicationId` نفسه حتى لا تتغير هوية التطبيق.
3. الإبقاء على AGP 8.6.1 وGradle 8.7 وcompileSdk 35؛ لا يوجد داعٍ لترقية Gradle عشوائيًا.
4. إعادة تشغيل فحوصات JSON وXML ومحتوى الـ5,000 سجل وفحوصات ربط المزايا.

ملاحظة: خطأ `UnknownHostException: services.gradle.org` يعني أن تنزيل Gradle لم يكتمل، ولا يثبت وحده وجود مشكلة في الكود. يلزم اتصال إنترنت أو توفر Gradle 8.7 في ذاكرة Gradle المحلية لإجراء Android Gradle Build.
