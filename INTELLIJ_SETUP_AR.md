# SupplyFlow - إعدادات IntelliJ IDEA 2026.2.6

## تم إنشاء الإعدادات بنجاح ✅

تم تجهيز المشروع ليشتغل مباشرة على **IntelliJ IDEA 2026.2.6** بدون أي خطوات إضافية.

---

## طريقة فتح المشروع

### الطريقة الأسهل (موصى بها):
1. افتح **IntelliJ IDEA 2026.2.6**
2. من القائمة: `File > Open...`
3. اختر مجلد المشروع: `D:\ASH_CODE\SupplyFlow\SupplyFlow`
4. اضغط **OK** وانتظر حتى ينتهي الفهرسة (Indexing)

### أو:
- اسحب مجلد المشروع كاملاً إلى نافذة IntelliJ
- أو انقر نقراً مزدوجاً على ملف `SupplyFlow.iml` (سيفتح المشروع تلقائياً)

---

## الإعدادات المُعدّة مسبقاً

### 1. هيكلية المشروع (Project Structure)
- **Project SDK**: Java 17+ (سيطلب IntelliJ تحديد الـ JDK إذا لم يكن معرّفاً)
- **Language Level**: JDK 17
- **Source Folder**: `src/main/java` (مُعلّم كمصدر)
- **Resources Folder**: `src/main/resources` (مُعلّم كـ Resources)
- **Output**: `out` (مجلد المخرجات الافتراضي)
- **Encoding**: UTF-8 (مهم جداً للنصوص العربية)

### 2. Run Configurations جاهزة
في شريط الأدوات العلوي، ستجد 3 إعدادات تشغيل جاهزة:

| الإعداد | الوصف | كيفية التشغيل |
|--------|-------|---------------|
| **Main - Desktop + Web** | تشغيل التطبيق الكامل (Desktop + خادم الويب للموبايل) | الزر الأخضر ▶️ |
| **Server Only** | تشغيل خادم الويب فقط (بدون نافذة) | `--server --port 8080` |
| **SelfTest** | اختبار تلقائي (49 اختبار) | `--selftest` |

### 3. متطلبات التشغيل
- **JDK 17 أو أحدث** (يُفضّل JDK 21 LTS)
  - تحقق: `java -version`
  - إذا لم يكن لديك JDK، نزّله من: https://adoptium.net
  - في IntelliJ: `File > Project Structure > SDKs` ثم أضف JDK

---

## حسابات تسجيل الدخول (بيانات تجريبية)

| المستخدم | كلمة المرور | الدور |
|----------|-------------|-------|
| admin | admin123 | مدير النظام (كل شيء) |
| manager | manager123 | مدير مخزن |
| store | store123 | أمين مخزن (استلام / توريد) |
| viewer | viewer123 | مشاهد (قراءة فقط) |

---

## تشغيل المشروع خطوة بخطوة

1. **افتح المشروع** في IntelliJ كما هو موضح أعلاه
2. **تأكد من JDK**: اذهب إلى `File > Project Structure > Project` وتأكد أن Project SDK مضبوط على JDK 17 أو 21
3. **اختر Run Configuration**: من القائمة المنسدلة بجانب زر التشغيل الأخضر، اختر `Main - Desktop + Web`
4. **اضغط زر التشغيل** ▶️ أو `Shift + F10`
5. ستظهر نافذة تسجيل الدخول + عنوان خادم الويب في وحدة التحكم (Console)
   - مثال: `http://192.168.1.5:8080/`
6. **سجّل الدخول** بحساب `admin / admin123`

---

## بناء ملف JAR (اختياري)

إذا أردت بناء ملف `.jar` قابل للتشغيل:

### الطريقة 1: من IntelliJ
1. `File > Project Structure > Artifacts`
2. اضغط `+` ثم `JAR > From modules with dependencies`
3. اختر Main Class: `com.supplyflow.Main`
4. اضغط OK ثم `Build > Build Artifacts > Build`

### الطريقة 2: باستخدام build.bat
- انقر نقراً مزدوجاً على `build.bat` في مجلد المشروع
- سيُبنى ملف `SupplyFlow.jar`

### الطريقة 3: من Terminal داخل IntelliJ
```bash
build.bat
# أو
java -jar SupplyFlow.jar
```

---

## اختصارات مفيدة في IntelliJ

| الاختصار | الوظيفة |
|---------|---------|
| `Shift + F10` | تشغيل التطبيق |
| `Shift + F9` | تشغيل في وضع Debug |
| `Ctrl + Shift + F10` | تشغيل بواسطة... |
| `Ctrl + F9` | إعادة بناء المشروع (Build) |
| `Alt + Insert` | توليد كود (Getters, Setters...) |
| `Ctrl + B` | الانتقال إلى تعريف الدالة/الكلاس |

---

## هيكلية المشروع

```
SupplyFlow/
├── src/main/java/com/supplyflow/
│   ├── Main.java              (نقطة الدخول الرئيسية)
│   ├── core/                  (المنطق الأساسي: قاعدة البيانات، الخدمات، الأمن)
│   ├── desktop/               (واجهة Swing لسطح المكتب)
│   └── web/                   (خادم HTTP + API للموبايل)
├── src/main/resources/web/    (ملفات الويب: HTML/CSS/JS)
├── .idea/                     (إعدادات IntelliJ - تم إنشاؤها الآن)
├── SupplyFlow.iml             (ملف وحدة IntelliJ)
├── build.bat / build.sh       (سكربتات بناء JAR)
├── run.bat / run.sh           (سكربتات تشغيل سريع)
└── HOW_TO_RUN.txt             (دليل التشغيل الأصلي)
```

---

## ملاحظات مهمة ⚠️

1. **JDK مطلوب**: المشروع يحتاج Java 17+، تأكد من تثبيت JDK (ليس JRE فقط)
2. **Encoding UTF-8**: تم ضبطه مسبقاً لدعم العربية بشكل صحيح
3. **مجلد data**: سيتم إنشاؤه تلقائياً عند أول تشغيل (يحتوي على قاعدة البيانات)
4. **المنفذ 8080**: إذا كان مشغولاً، غيّره من Run Configuration أو استخدم `--port 8081`
5. **جدار الحماية**: عند أول تشغيل، قد يطلب Windows السماح لـ Java بالمرور عبر الجدار الناري - وافق على "Private network"

---

## استكشاف الأخطاء

### المشكلة: "No JDK defined"
**الحل**: 
- `File > Project Structure > SDKs > + > JDK`
- اختر مجلد تثبيت JDK 17+ (مثال: `C:\Program Files\Java\jdk-21`)

### المشكلة: خطأ في ترميز العربية (؟؟؟)
**الحل**: تم ضبط UTF-8 مسبقاً، لكن تأكد من:
- `File > Settings > Editor > File Encodings` = UTF-8
- VM Parameters فيها `-Dfile.encoding=UTF-8` (مُعدّة مسبقاً)

### المشكلة: المنفذ 8080 مشغول
**الحل**: غيّر رقم المنفذ في Run Configuration:
- `Run > Edit Configurations > Main`
- أضف في Program parameters: `--port 8081`

---

**تم إعداد المشروع بنجاح لـ IntelliJ IDEA 2026.2.6 🎉**
