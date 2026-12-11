package com.supplyflow.core;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Single source of translations (English / Arabic) shared by the desktop UI, reports and the mobile web app. */
public final class I18n {
    private static final Map<String, String[]> T = new LinkedHashMap<>();
    private static volatile boolean arabic = true;

    private I18n() {}

    public static boolean isAr() { return arabic; }

    public static void setArabic(boolean ar) { arabic = ar; }

    /** Translation for the current desktop language. */
    public static String t(String key) { return t(arabic, key); }

    public static String t(boolean ar, String key) {
        String[] v = T.get(key);
        if (v == null) return key;
        return ar ? v[1] : v[0];
    }

    public static boolean has(String key) { return T.containsKey(key); }

    /** Whole dictionary of one language (used by the mobile web app). */
    public static Map<String, String> dictionary(boolean ar) {
        Map<String, String> m = new HashMap<>();
        for (Map.Entry<String, String[]> e : T.entrySet()) m.put(e.getKey(), ar ? e.getValue()[1] : e.getValue()[0]);
        return m;
    }

    private static void k(String key, String en, String ar) { T.put(key, new String[]{en, ar}); }

    static {
        k("app.name", "SupplyFlow", "سبلاي فلو");
        k("app.fullname", "Receiving & Supply Management System", "نظام إدارة الاستلام والتوريد");
        k("app.tagline", "Smart control of goods receiving, supply and stock", "تحكم ذكي في استلام البضائع وتوريدها والمخزون");
        k("login.welcome", "Welcome back", "مرحباً بعودتك");
        k("login.sub", "Sign in to continue", "سجّل الدخول للمتابعة");
        k("login.hint", "Demo: admin / admin123", "تجريبي: admin / admin123");
        k("btn.login", "Sign in", "تسجيل الدخول");
        k("btn.logout", "Sign out", "تسجيل الخروج");
        k("btn.add", "Add", "إضافة");
        k("btn.edit", "Edit", "تعديل");
        k("btn.delete", "Delete", "حذف");
        k("btn.refresh", "Refresh", "تحديث");
        k("btn.export", "Export CSV", "تصدير CSV");
        k("btn.print", "Print", "طباعة");
        k("btn.save", "Save", "حفظ");
        k("btn.cancel", "Cancel", "إلغاء");
        k("btn.close", "Close", "إغلاق");
        k("btn.view", "View", "عرض");
        k("btn.yes", "Yes", "نعم");
        k("btn.no", "No", "لا");
        k("btn.ok", "OK", "موافق");
        k("btn.newReceipt", "New receiving note", "إذن استلام جديد");
        k("btn.newIssue", "New supply note", "إذن توريد جديد");
        k("btn.cancelDoc", "Cancel note", "إلغاء الإذن");
        k("btn.run", "Run report", "عرض التقرير");
        k("btn.backup", "Backup data", "نسخ احتياطي");
        k("btn.changePw", "Change password", "تغيير كلمة المرور");
        k("btn.addLine", "Add item", "إضافة صنف");
        k("btn.removeLine", "Remove selected", "حذف المحدد");
        k("btn.saveNote", "Save & post", "حفظ وترحيل");
        k("nav.dashboard", "Dashboard", "لوحة التحكم");
        k("nav.receiving", "Receiving", "الاستلام");
        k("nav.supply", "Supply (Issue)", "التوريد (الصرف)");
        k("nav.stock", "Stock", "المخزون");
        k("nav.products", "Products", "الأصناف");
        k("nav.categories", "Categories", "التصنيفات");
        k("nav.suppliers", "Suppliers", "الموردون");
        k("nav.customers", "Customers / Depts", "العملاء / الجهات");
        k("nav.warehouses", "Warehouses", "المخازن");
        k("nav.reports", "Reports", "التقارير");
        k("nav.users", "Users", "المستخدمون");
        k("nav.audit", "Audit log", "سجل العمليات");
        k("nav.about", "About & Settings", "عن النظام والإعدادات");
        k("nav.more", "More", "المزيد");
        k("lbl.search", "Search", "بحث");
        k("lbl.username", "Username", "اسم المستخدم");
        k("lbl.password", "Password", "كلمة المرور");
        k("lbl.oldPassword", "Current password", "كلمة المرور الحالية");
        k("lbl.newPassword", "New password", "كلمة المرور الجديدة");
        k("lbl.fullName", "Full name", "الاسم الكامل");
        k("lbl.role", "Role", "الصلاحية");
        k("lbl.active", "Active", "نشط");
        k("lbl.lastLogin", "Last login", "آخر دخول");
        k("lbl.name", "Name", "الاسم");
        k("lbl.nameAr", "Name (Arabic)", "الاسم بالعربية");
        k("lbl.nameEn", "Name (English)", "الاسم بالإنجليزية");
        k("lbl.phone", "Phone", "الهاتف");
        k("lbl.email", "Email", "البريد الإلكتروني");
        k("lbl.address", "Address", "العنوان");
        k("lbl.location", "Location", "الموقع");
        k("lbl.reference", "Reference / Invoice no.", "المرجع / رقم الفاتورة");
        k("lbl.notes", "Notes", "ملاحظات");
        k("lbl.available", "Available", "المتاح");
        k("lbl.report", "Report", "التقرير");
        k("lbl.from", "From", "من");
        k("lbl.to", "To", "إلى");
        k("lbl.allWarehouses", "All warehouses", "كل المخازن");
        k("lbl.rows", "Rows", "عدد الصفوف");
        k("lbl.welcome", "Welcome", "مرحباً");
        k("lbl.last7", "Last 7 days (value)", "آخر 7 أيام (القيمة)");
        k("lbl.recent", "Recent notes", "آخر الأذونات");
        k("lbl.version", "Version", "الإصدار");
        k("lbl.language", "Language", "اللغة");
        k("lbl.all", "All", "الكل");
        k("col.code", "Code", "الكود");
        k("col.product", "Product", "الصنف");
        k("col.category", "Category", "التصنيف");
        k("col.warehouse", "Warehouse", "المخزن");
        k("col.unit", "Unit", "الوحدة");
        k("col.qty", "Quantity", "الكمية");
        k("col.min", "Min. level", "الحد الأدنى");
        k("col.value", "Value", "القيمة");
        k("col.status", "Status", "الحالة");
        k("col.price", "Unit price", "سعر الوحدة");
        k("col.total", "Total", "الإجمالي");
        k("col.date", "Date", "التاريخ");
        k("col.number", "Number", "الرقم");
        k("col.kind", "Type", "النوع");
        k("col.qtychange", "Change", "التغيير");
        k("col.balance", "Balance", "الرصيد");
        k("col.user", "User", "المستخدم");
        k("col.supplier", "Supplier", "المورد");
        k("col.customer", "Customer / Dept.", "العميل / الجهة");
        k("col.party", "Party", "الجهة");
        k("col.items", "Items", "الأصناف");
        k("col.time", "Time", "الوقت");
        k("col.action", "Action", "الإجراء");
        k("col.details", "Details", "التفاصيل");
        k("st.ok", "In stock", "متوفر");
        k("st.low", "Low", "منخفض");
        k("st.out", "Out of stock", "نفد");
        k("doc.POSTED", "Posted", "مرحّل");
        k("doc.CANCELLED", "Cancelled", "ملغي");
        k("doc.RECEIPT", "Receiving", "استلام");
        k("doc.ISSUE", "Supply", "توريد");
        k("mv.RECEIPT", "Receiving", "استلام");
        k("mv.ISSUE", "Supply", "توريد");
        k("mv.REVERSE_RECEIPT", "Receiving reversed", "عكس استلام");
        k("mv.REVERSE_ISSUE", "Supply reversed", "عكس توريد");
        k("role.ADMIN", "Administrator", "مدير النظام");
        k("role.MANAGER", "Warehouse manager", "مدير مخازن");
        k("role.STOREKEEPER", "Storekeeper", "أمين مخزن");
        k("role.VIEWER", "Viewer / Auditor", "مراجع (عرض فقط)");
        k("unit.PCS", "Piece", "قطعة");
        k("unit.BOX", "Box", "علبة");
        k("unit.CARTON", "Carton", "كرتونة");
        k("unit.KG", "Kg", "كجم");
        k("unit.LITER", "Liter", "لتر");
        k("unit.METER", "Meter", "متر");
        k("unit.SET", "Set", "طقم");
        k("perm.view", "View", "عرض");
        k("perm.post", "Receive / Supply", "استلام / توريد");
        k("perm.cancel", "Cancel notes", "إلغاء الأذونات");
        k("perm.master", "Edit master data", "تعديل البيانات الأساسية");
        k("perm.users", "Manage users", "إدارة المستخدمين");
        k("rep.stock", "Stock balances", "أرصدة المخزون");
        k("rep.low", "Low stock", "أصناف تحت الحد الأدنى");
        k("rep.movements", "Stock movements", "حركة المخزون");
        k("rep.receipts", "Receiving notes", "أذونات الاستلام");
        k("rep.issues", "Supply notes", "أذونات التوريد");
        k("rep.valuation", "Valuation by category", "تقييم المخزون بالتصنيف");
        k("kpi.products", "Products", "الأصناف");
        k("kpi.value", "Stock value", "قيمة المخزون");
        k("kpi.valueSub", "At cost price", "بسعر التكلفة");
        k("kpi.receipts", "Receipts this month", "استلام هذا الشهر");
        k("kpi.issues", "Supplies this month", "توريد هذا الشهر");
        k("kpi.low", "Low / out of stock", "منخفض / نافد");
        k("voucher.receipt", "Goods Receiving Note", "إذن استلام بضاعة");
        k("voucher.issue", "Goods Supply Note", "إذن توريد (صرف) بضاعة");
        k("voucher.storekeeper", "Storekeeper", "أمين المخزن");
        k("voucher.supplierSign", "Supplier signature", "توقيع المورد");
        k("voucher.receiverSign", "Receiver signature", "توقيع المستلم");
        k("voucher.manager", "Manager", "المدير");
        k("msg.select", "Please select a row first.", "برجاء اختيار صف أولاً.");
        k("msg.confirmDelete", "Delete the selected record?", "هل تريد حذف السجل المحدد؟");
        k("msg.confirmCancel", "Cancel note", "هل تريد إلغاء الإذن");
        k("msg.exported", "File saved:", "تم حفظ الملف:");
        k("msg.savedNote", "Saved and posted:", "تم الحفظ والترحيل:");
        k("msg.askPrint", "Print the voucher now?", "هل تريد طباعة الإذن الآن؟");
        k("msg.backupDone", "Backup created:", "تم إنشاء النسخة الاحتياطية:");
        k("msg.pwChanged", "Password changed successfully.", "تم تغيير كلمة المرور بنجاح.");
        k("msg.saved", "Saved successfully.", "تم الحفظ بنجاح.");
        k("about.aimTitle", "System aim", "هدف النظام");
        k("about.aim", "To control the full cycle of goods: receiving from suppliers, storing in warehouses, and supplying to customers / departments, with an accurate real-time stock balance, full traceability and no manual paperwork.", "التحكم في دورة البضائع بالكامل: الاستلام من الموردين، والتخزين في المخازن، والتوريد (الصرف) للعملاء والجهات، مع رصيد مخزون دقيق لحظياً وإمكانية تتبع كاملة دون أعمال ورقية يدوية.");
        k("about.servicesTitle", "Services", "الخدمات");
        k("about.services", "• Receiving notes from suppliers (stock in)\n• Supply / issue notes to customers or departments (stock out) with insufficient-stock protection\n• Products, categories, suppliers, customers and multi-warehouse management\n• Live stock balances, low-stock alerts and stock movement ledger\n• Reports: balances, low stock, movements, receiving, supply, valuation (CSV export and print)\n• Printable vouchers, cancellation with automatic reversal, audit log, backup\n• Arabic / English interface with RTL support, desktop and mobile access", "• أذونات استلام من الموردين (إضافة للمخزون)\n• أذونات توريد/صرف للعملاء أو الجهات (خصم من المخزون) مع منع الصرف عند عدم كفاية الرصيد\n• إدارة الأصناف والتصنيفات والموردين والعملاء والمخازن المتعددة\n• أرصدة مخزون لحظية وتنبيهات النقص وسجل حركة المخزون\n• تقارير: الأرصدة، النقص، الحركة، الاستلام، التوريد، التقييم (تصدير CSV وطباعة)\n• طباعة الأذونات، إلغاء الإذن مع عكس الحركة تلقائياً، سجل العمليات، نسخ احتياطي\n• واجهة عربية / إنجليزية تدعم الاتجاه من اليمين لليسار، مع نسخة سطح المكتب والموبايل");
        k("about.rolesTitle", "Roles & permissions", "الأدوار والصلاحيات");
        k("about.mobileTitle", "Mobile app", "تطبيق الموبايل");
        k("about.mobile", "Open one of these addresses in the browser of any phone connected to the same Wi-Fi, then use \"Add to Home screen\" to install it like an app:", "افتح أحد هذه العناوين من متصفح أي هاتف متصل بنفس شبكة الواي فاي، ثم اختر \"إضافة إلى الشاشة الرئيسية\" لتثبيته كتطبيق:");
        k("about.mobileOff", "The mobile server is not running.", "خادم الموبايل غير مشغّل.");
        k("about.appearance", "Appearance", "الإعدادات");
        k("about.data", "Data folder", "مجلد البيانات");
        k("about.accountTitle", "Account & data", "الحساب والبيانات");
        k("err.login", "Wrong username or password.", "اسم المستخدم أو كلمة المرور غير صحيحة.");
        k("err.locked", "Too many failed attempts. Try again in %s minute(s).", "محاولات خاطئة كثيرة. حاول مرة أخرى بعد %s دقيقة.");
        k("err.perm", "You do not have permission for this action.", "ليست لديك صلاحية لتنفيذ هذا الإجراء.");
        k("err.required", "Please fill in all required fields.", "برجاء ملء جميع الحقول المطلوبة.");
        k("err.number", "Invalid number: %s", "رقم غير صالح: %s");
        k("err.negative", "Values cannot be negative.", "لا يمكن إدخال قيم سالبة.");
        k("err.notfound", "Record not found.", "السجل غير موجود.");
        k("err.inuse", "This record is used by other data and cannot be deleted (deactivate it instead).", "هذا السجل مستخدم في بيانات أخرى ولا يمكن حذفه (يمكنك إلغاء تنشيطه).");
        k("err.duplicate", "Already exists: %s", "موجود بالفعل: %s");
        k("err.category", "Please choose a category.", "برجاء اختيار التصنيف.");
        k("err.username", "Username must be 3-30 characters (letters, digits, . _ -).", "اسم المستخدم من 3 إلى 30 حرفاً (حروف إنجليزية وأرقام و . _ -).");
        k("err.pwshort", "Password must be at least 6 characters.", "كلمة المرور يجب ألا تقل عن 6 أحرف.");
        k("err.oldpw", "Current password is incorrect.", "كلمة المرور الحالية غير صحيحة.");
        k("err.lastadmin", "At least one active administrator is required.", "يجب أن يبقى مدير نظام نشط واحد على الأقل.");
        k("err.selfdelete", "You cannot delete your own account.", "لا يمكنك حذف حسابك الحالي.");
        k("err.date", "Invalid date (use yyyy-MM-dd).", "تاريخ غير صالح (استخدم yyyy-MM-dd).");
        k("err.futuredate", "The date cannot be in the future.", "لا يمكن أن يكون التاريخ في المستقبل.");
        k("err.party", "Please choose an active supplier / customer.", "برجاء اختيار مورد / عميل نشط.");
        k("err.warehouse", "Please choose an active warehouse.", "برجاء اختيار مخزن نشط.");
        k("err.product", "Please choose an active product.", "برجاء اختيار صنف نشط.");
        k("err.nolines", "Add at least one item.", "أضف صنفاً واحداً على الأقل.");
        k("err.qty", "Quantity must be greater than zero.", "الكمية يجب أن تكون أكبر من صفر.");
        k("err.insufficient", "Insufficient stock for %s. Available: %s, requested: %s.", "الرصيد غير كافٍ للصنف %s. المتاح: %s، المطلوب: %s.");
        k("err.alreadycancelled", "This note is already cancelled.", "هذا الإذن ملغي بالفعل.");
        k("err.cancelstock", "Cannot cancel: stock of %s was already consumed.", "لا يمكن الإلغاء: تم صرف رصيد الصنف %s بالفعل.");
        k("err.save", "Could not save data: %s", "تعذر حفظ البيانات: %s");
        k("lbl.fontSize", "Font size", "حجم الخط");
        k("lbl.compact", "Compact sidebar", "الشريط الجانبي مضغوط");
        k("err.badrequest", "Invalid request.", "طلب غير صالح.");
        k("err.unauth", "Please sign in first.", "برجاء تسجيل الدخول أولاً.");
        k("err.unexpected", "Unexpected error.", "حدث خطأ غير متوقع.");
    }
}
