# SupplyFlow — نظام إدارة الاستلام والتوريد

نظام سطح مكتب (Java Swing) لإدارة المخازن: استلام وتوريد الأصناف، أرصدة لحظية، تقارير، صلاحيات مستخدمين، ودعم كامل للعربية/الإنجليزية، مع خادم ويب مدمج لتطبيق موبايل على نفس شبكة الواي فاي.

## التشغيل

### المطلوب
- Java 17+ (JDK 21 موصى به)

### تشغيل جاهز
- Windows: انقر نقراً مزدوجاً `run.bat`
- Linux/Mac: `./run.sh`

### من IntelliJ IDEA
- افتح مجلد المشروع، تأكد أن `src/main/java` مُعلّم كمصدر و `src/main/resources` كمورد
- شغّل `Main - Desktop + Web` من إعدادات التشغيل، أو كليك يمين على `Main.java > Run`

حسابات تجريبية: `admin / admin123` — `manager / manager123` — `store / store123` — `viewer / viewer123`

## البناء
- `build.bat` (Windows) أو `./build.sh` — ينتج `SupplyFlow.jar`

## الاختبار
```
java -jar SupplyFlow.jar --selftest
```

## الهيكل
- `src/main/java/com/supplyflow/core` — الخدمات وقاعدة البيانات والأمان
- `src/main/java/com/supplyflow/desktop` — واجهة سطح المكتب
- `src/main/java/com/supplyflow/web` — خادم الموبايل
- `src/main/resources/web` — ملفات التطبيق للموبايل
- `docs/` — تقرير المشروع ورسم ERD

راجع `HOW_TO_RUN.txt` و `INTELLIJ_SETUP_AR.md` لباقي التفاصيل.
