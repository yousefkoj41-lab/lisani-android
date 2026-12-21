# مساعدة مزامنة Gradle

إذا ظهرت رسالة `Connection reset by peer` أو `UnknownHostException` أثناء المزامنة، فهذا يشير عادة إلى تعذر تنزيل Gradle أو أحد مكونات البناء، ولا يثبت وحده وجود خطأ في كود Java.

1. جرّب شبكة إنترنت أخرى أو نقطة اتصال الهاتف.
2. من Android Studio افتح **Settings → Build, Execution, Deployment → Build Tools → Gradle**.
3. اضبط **Gradle JDK** على JDK 17 أو 21.
4. اضغط **File → Sync Project with Gradle Files**.
5. بعد نجاح المزامنة اختر **Build → Build APK(s)**.

إعداد المشروع الحالي يستخدم Gradle 8.7 وAndroid Gradle Plugin 8.6.1 وAndroid SDK 35.
