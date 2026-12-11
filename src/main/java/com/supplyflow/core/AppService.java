package com.supplyflow.core;

import com.supplyflow.core.Models.*;
import java.io.*;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Business layer: authentication, master data, receiving / supply notes, stock, reports, audit.
 * Every public method is synchronized, validates its input and enforces role permissions.
 */
public final class AppService {
    public static final String APP_NAME = "SupplyFlow";
    public static final String APP_VERSION = "1.0.0";
    public static final List<String> UNITS = List.of("PCS", "BOX", "CARTON", "KG", "LITER", "METER", "SET");

    private final Store store;
    private final Database db;
    private final Map<String, long[]> attempts = new HashMap<>();
    private long version;

    public AppService(Store store) {
        this.store = store;
        this.db = store.load();
        if (db.users.isEmpty()) seed();
    }

    public static double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }

    public static <T> T copy(T o) {
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            try (ObjectOutputStream oo = new ObjectOutputStream(bo)) { oo.writeObject(o); }
            try (ObjectInputStream oi = new ObjectInputStream(new ByteArrayInputStream(bo.toByteArray()))) {
                @SuppressWarnings("unchecked") T r = (T) oi.readObject();
                return r;
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public Path dataDir() { return store.dir(); }

    // ================================================================ security
    public synchronized User login(String username, String password) {
        String key = username == null ? "" : username.trim().toLowerCase();
        long[] a = attempts.computeIfAbsent(key, k -> new long[2]);
        long now = System.currentTimeMillis();
        if (a[1] > now) throw new AppException("err.locked", (a[1] - now) / 60000 + 1);
        User u = findUser(key);
        boolean ok = u != null && u.active && Security.verify(password, u.salt, u.passwordHash);
        if (u == null) Security.verify(password, Security.newSalt(), "x");
        if (!ok) {
            if (++a[0] >= 5) { a[0] = 0; a[1] = now + 5 * 60_000L; }
            log(key, "LOGIN_FAILED", "");
            persist();
            throw new AppException("err.login");
        }
        a[0] = 0;
        u.lastLogin = LocalDateTime.now();
        log(u.username, "LOGIN", "");
        persist();
        return u;
    }

    public synchronized void changePassword(User actor, String oldPw, String newPw) {
        User u = byId(db.users, actor.id);
        if (u == null || !Security.verify(oldPw, u.salt, u.passwordHash)) throw new AppException("err.oldpw");
        checkPassword(newPw);
        u.salt = Security.newSalt();
        u.passwordHash = Security.hash(newPw, u.salt);
        log(u.username, "PASSWORD_CHANGED", "");
        persist();
    }

    private static void checkPassword(String pw) {
        if (pw == null || pw.length() < 6) throw new AppException("err.pwshort");
    }

    private User findUser(String lowerName) {
        for (User u : db.users) if (u.username.equalsIgnoreCase(lowerName)) return u;
        return null;
    }

    private void need(boolean ok) {
        if (!ok) throw AppException.forbidden();
    }

    // ================================================================ generic helpers
    private static <T extends Entity> T byId(List<T> list, long id) {
        for (T e : list) if (e.id == id) return e;
        return null;
    }

    private <T extends Entity> void upsert(String table, List<T> list, T e) {
        if (e.id == 0) {
            e.id = db.nextId(table);
            list.add(e);
        } else {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).id == e.id) { list.set(i, e); return; }
            }
            throw new AppException("err.notfound");
        }
    }

    /** Incremented after every change; the desktop UI polls it to refresh when the mobile app changed data. */
    public synchronized long version() { return version; }

    private void persist() {
        version++;
        try {
            store.save(db);
        } catch (IOException e) {
            throw new AppException("err.save", e.getMessage());
        }
    }

    private void log(String user, String action, String details) {
        AuditEntry a = new AuditEntry();
        a.id = db.nextId("audit");
        a.username = user;
        a.action = action;
        a.details = details;
        db.audit.add(a);
        if (db.audit.size() > 5000) db.audit.subList(0, db.audit.size() - 5000).clear();
    }

    private static String fmt(double v) { return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v); }

    private static String bi(Product p) { return p.nameAr + " / " + p.nameEn; }

    private static String blank(String s) { return s == null ? "" : s.trim(); }

    private static void need2(String a, String b) {
        if (blank(a).isEmpty() && blank(b).isEmpty()) throw new AppException("err.required");
    }

    // ================================================================ read access
    public synchronized List<User> users() { return new ArrayList<>(db.users); }
    public synchronized List<Category> categories() { return new ArrayList<>(db.categories); }
    public synchronized List<Product> products() { return new ArrayList<>(db.products); }
    public synchronized List<Supplier> suppliers() { return new ArrayList<>(db.suppliers); }
    public synchronized List<Customer> customers() { return new ArrayList<>(db.customers); }
    public synchronized List<Warehouse> warehouses() { return new ArrayList<>(db.warehouses); }
    public synchronized List<AuditEntry> auditLog() {
        List<AuditEntry> l = new ArrayList<>(db.audit);
        Collections.reverse(l);
        return l;
    }

    public synchronized List<Document> documents(DocType type) {
        List<Document> l = new ArrayList<>();
        for (Document d : db.documents) if (d.type == type) l.add(d);
        l.sort((x, y) -> Long.compare(y.id, x.id));
        return l;
    }

    public synchronized Document document(long id) { return byId(db.documents, id); }
    public synchronized Product product(long id) { return byId(db.products, id); }
    public synchronized Category category(long id) { return byId(db.categories, id); }
    public synchronized Warehouse warehouse(long id) { return byId(db.warehouses, id); }
    public synchronized Supplier supplier(long id) { return byId(db.suppliers, id); }
    public synchronized Customer customer(long id) { return byId(db.customers, id); }
    public synchronized User user(long id) { return byId(db.users, id); }

    /** Raw stock rows (warehouse, product, quantity) for client side lookups. */
    public synchronized List<Map<String, Object>> stockRows() {
        List<Map<String, Object>> l = new ArrayList<>();
        for (Map.Entry<String, Double> e : db.stock.entrySet()) {
            String[] k = e.getKey().split(":");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("warehouseId", Long.parseLong(k[0]));
            m.put("productId", Long.parseLong(k[1]));
            m.put("qty", e.getValue());
            l.add(m);
        }
        return l;
    }

    public synchronized double stockOf(long warehouseId, long productId) {
        return db.stock.getOrDefault(Database.stockKey(warehouseId, productId), 0.0);
    }

    public synchronized double totalStock(long productId) {
        double t = 0;
        for (Warehouse w : db.warehouses) t += stockOf(w.id, productId);
        return round(t);
    }

    public synchronized String partyName(Document d, boolean ar) {
        Named n = d.type == DocType.RECEIPT ? byId(db.suppliers, d.partyId) : byId(db.customers, d.partyId);
        return n == null ? "-" : n.name(ar);
    }

    // ================================================================ master data
    public synchronized void saveCategory(User actor, Category c) {
        need(Perm.canEditMaster(actor.role));
        need2(c.nameAr, c.nameEn);
        if (blank(c.nameAr).isEmpty()) c.nameAr = c.nameEn.trim();
        if (blank(c.nameEn).isEmpty()) c.nameEn = c.nameAr.trim();
        boolean isNew = c.id == 0;
        upsert("category", db.categories, c);
        log(actor.username, isNew ? "CATEGORY_ADD" : "CATEGORY_EDIT", c.nameEn);
        persist();
    }

    public synchronized void deleteCategory(User actor, long id) {
        need(Perm.canEditMaster(actor.role));
        for (Product p : db.products) if (p.categoryId == id) throw new AppException("err.inuse");
        Category c = byId(db.categories, id);
        if (c == null) throw new AppException("err.notfound");
        db.categories.remove(c);
        log(actor.username, "CATEGORY_DELETE", c.nameEn);
        persist();
    }

    public synchronized void saveProduct(User actor, Product p) {
        need(Perm.canEditMaster(actor.role));
        need2(p.nameAr, p.nameEn);
        p.code = blank(p.code).toUpperCase();
        if (p.code.isEmpty()) throw new AppException("err.required");
        if (blank(p.nameAr).isEmpty()) p.nameAr = p.nameEn.trim();
        if (blank(p.nameEn).isEmpty()) p.nameEn = p.nameAr.trim();
        if (byId(db.categories, p.categoryId) == null) throw new AppException("err.category");
        if (p.minStock < 0 || p.price < 0) throw new AppException("err.negative");
        if (!UNITS.contains(p.unit)) throw new AppException("err.badrequest");
        p.minStock = round(p.minStock);
        p.price = round(p.price);
        for (Product o : db.products) if (o.id != p.id && o.code.equalsIgnoreCase(p.code)) throw new AppException("err.duplicate", p.code);
        boolean isNew = p.id == 0;
        upsert("product", db.products, p);
        log(actor.username, isNew ? "PRODUCT_ADD" : "PRODUCT_EDIT", p.code);
        persist();
    }

    public synchronized void deleteProduct(User actor, long id) {
        need(Perm.canEditMaster(actor.role));
        Product p = byId(db.products, id);
        if (p == null) throw new AppException("err.notfound");
        for (Movement m : db.movements) if (m.productId == id) throw new AppException("err.inuse");
        db.products.remove(p);
        log(actor.username, "PRODUCT_DELETE", p.code);
        persist();
    }

    public synchronized void saveSupplier(User actor, Supplier s) {
        need(Perm.canEditMaster(actor.role));
        s.name = blank(s.name);
        if (s.name.isEmpty()) throw new AppException("err.required");
        boolean isNew = s.id == 0;
        upsert("supplier", db.suppliers, s);
        log(actor.username, isNew ? "SUPPLIER_ADD" : "SUPPLIER_EDIT", s.name);
        persist();
    }

    public synchronized void deleteSupplier(User actor, long id) {
        need(Perm.canEditMaster(actor.role));
        Supplier s = byId(db.suppliers, id);
        if (s == null) throw new AppException("err.notfound");
        for (Document d : db.documents) if (d.type == DocType.RECEIPT && d.partyId == id) throw new AppException("err.inuse");
        db.suppliers.remove(s);
        log(actor.username, "SUPPLIER_DELETE", s.name);
        persist();
    }

    public synchronized void saveCustomer(User actor, Customer c) {
        need(Perm.canEditMaster(actor.role));
        c.name = blank(c.name);
        if (c.name.isEmpty()) throw new AppException("err.required");
        boolean isNew = c.id == 0;
        upsert("customer", db.customers, c);
        log(actor.username, isNew ? "CUSTOMER_ADD" : "CUSTOMER_EDIT", c.name);
        persist();
    }

    public synchronized void deleteCustomer(User actor, long id) {
        need(Perm.canEditMaster(actor.role));
        Customer c = byId(db.customers, id);
        if (c == null) throw new AppException("err.notfound");
        for (Document d : db.documents) if (d.type == DocType.ISSUE && d.partyId == id) throw new AppException("err.inuse");
        db.customers.remove(c);
        log(actor.username, "CUSTOMER_DELETE", c.name);
        persist();
    }

    public synchronized void saveWarehouse(User actor, Warehouse w) {
        need(Perm.canEditMaster(actor.role));
        need2(w.nameAr, w.nameEn);
        w.code = blank(w.code).toUpperCase();
        if (w.code.isEmpty()) throw new AppException("err.required");
        if (blank(w.nameAr).isEmpty()) w.nameAr = w.nameEn.trim();
        if (blank(w.nameEn).isEmpty()) w.nameEn = w.nameAr.trim();
        for (Warehouse o : db.warehouses) if (o.id != w.id && o.code.equalsIgnoreCase(w.code)) throw new AppException("err.duplicate", w.code);
        boolean isNew = w.id == 0;
        upsert("warehouse", db.warehouses, w);
        log(actor.username, isNew ? "WAREHOUSE_ADD" : "WAREHOUSE_EDIT", w.code);
        persist();
    }

    public synchronized void deleteWarehouse(User actor, long id) {
        need(Perm.canEditMaster(actor.role));
        Warehouse w = byId(db.warehouses, id);
        if (w == null) throw new AppException("err.notfound");
        for (Document d : db.documents) if (d.warehouseId == id) throw new AppException("err.inuse");
        db.warehouses.remove(w);
        log(actor.username, "WAREHOUSE_DELETE", w.code);
        persist();
    }

    /** Creates or updates a user. {@code password} is required for new users and optional (reset) for existing ones. */
    public synchronized void saveUser(User actor, User u, String password) {
        need(Perm.canManageUsers(actor.role));
        u.username = blank(u.username).toLowerCase();
        u.fullName = blank(u.fullName);
        if (u.username.isEmpty() || u.fullName.isEmpty()) throw new AppException("err.required");
        if (!u.username.matches("[a-z0-9_.-]{3,30}")) throw new AppException("err.username");
        for (User o : db.users) if (o.id != u.id && o.username.equalsIgnoreCase(u.username)) throw new AppException("err.duplicate", u.username);
        User old = u.id == 0 ? null : byId(db.users, u.id);
        if (u.id != 0 && old == null) throw new AppException("err.notfound");
        if (old != null) {
            u.passwordHash = old.passwordHash;
            u.salt = old.salt;
            u.createdAt = old.createdAt;
            u.lastLogin = old.lastLogin;
            boolean wasAdmin = old.role == Role.ADMIN && old.active;
            boolean stillAdmin = u.role == Role.ADMIN && u.active;
            if (wasAdmin && !stillAdmin && activeAdmins() <= 1) throw new AppException("err.lastadmin");
        }
        if (blank(password).isEmpty()) {
            if (old == null) throw new AppException("err.pwshort");
        } else {
            checkPassword(password);
            u.salt = Security.newSalt();
            u.passwordHash = Security.hash(password, u.salt);
        }
        boolean isNew = u.id == 0;
        upsert("user", db.users, u);
        log(actor.username, isNew ? "USER_ADD" : "USER_EDIT", u.username);
        persist();
    }

    private int activeAdmins() {
        int n = 0;
        for (User u : db.users) if (u.role == Role.ADMIN && u.active) n++;
        return n;
    }

    public synchronized void deleteUser(User actor, long id) {
        need(Perm.canManageUsers(actor.role));
        User u = byId(db.users, id);
        if (u == null) throw new AppException("err.notfound");
        if (u.id == actor.id) throw new AppException("err.selfdelete");
        if (u.role == Role.ADMIN && u.active && activeAdmins() <= 1) throw new AppException("err.lastadmin");
        for (Document d : db.documents) if (d.userId == id) throw new AppException("err.inuse");
        db.users.remove(u);
        log(actor.username, "USER_DELETE", u.username);
        persist();
    }

    public synchronized String backup(User actor) {
        need(Perm.canBackup(actor.role));
        persist();
        try {
            String p = store.backup().toAbsolutePath().toString();
            log(actor.username, "BACKUP", p);
            persist();
            return p;
        } catch (IOException e) {
            throw new AppException("err.save", e.getMessage());
        }
    }

    // ================================================================ receiving / supply
    public synchronized Document createDocument(User actor, DocType type, LocalDate date, long partyId, long warehouseId,
                                                String reference, String notes, List<Line> lines) {
        need(Perm.canPost(actor.role));
        if (date == null) throw new AppException("err.date");
        if (date.isAfter(LocalDate.now().plusDays(1))) throw new AppException("err.futuredate");
        if (type == DocType.RECEIPT) {
            Supplier s = byId(db.suppliers, partyId);
            if (s == null || !s.active) throw new AppException("err.party");
        } else {
            Customer c = byId(db.customers, partyId);
            if (c == null || !c.active) throw new AppException("err.party");
        }
        Warehouse w = byId(db.warehouses, warehouseId);
        if (w == null || !w.active) throw new AppException("err.warehouse");
        if (lines == null || lines.isEmpty()) throw new AppException("err.nolines");

        Map<Long, Double> need = new LinkedHashMap<>();
        List<Line> clean = new ArrayList<>();
        for (Line l : lines) {
            Product p = byId(db.products, l.productId);
            if (p == null || !p.active) throw new AppException("err.product");
            if (!(l.qty > 0)) throw new AppException("err.qty");
            if (l.unitPrice < 0) throw new AppException("err.negative");
            clean.add(new Line(l.productId, round(l.qty), round(l.unitPrice)));
            need.merge(l.productId, round(l.qty), Double::sum);
        }
        if (type == DocType.ISSUE) {
            for (Map.Entry<Long, Double> e : need.entrySet()) {
                double have = stockOf(warehouseId, e.getKey());
                if (round(have) < round(e.getValue())) {
                    throw new AppException("err.insufficient", bi(byId(db.products, e.getKey())), fmt(have), fmt(e.getValue()));
                }
            }
        }
        Document d = new Document();
        d.id = db.nextId("document");
        d.number = (type == DocType.RECEIPT ? "REC-" : "ISS-") + String.format("%06d", db.nextId("docno-" + type));
        d.type = type;
        d.date = date;
        d.partyId = partyId;
        d.warehouseId = warehouseId;
        d.reference = blank(reference);
        d.notes = blank(notes);
        d.userId = actor.id;
        d.lines = clean;
        db.documents.add(d);
        for (Line l : clean) {
            move(d, type == DocType.RECEIPT ? MoveKind.RECEIPT : MoveKind.ISSUE, l.productId,
                    type == DocType.RECEIPT ? l.qty : -l.qty, actor.id);
        }
        log(actor.username, type == DocType.RECEIPT ? "RECEIPT_POST" : "ISSUE_POST", d.number);
        persist();
        return d;
    }

    private void move(Document d, MoveKind kind, long productId, double signedQty, long userId) {
        String key = Database.stockKey(d.warehouseId, productId);
        double bal = round(db.stock.getOrDefault(key, 0.0) + signedQty);
        db.stock.put(key, bal);
        Movement m = new Movement();
        m.id = db.nextId("movement");
        m.docId = d.id;
        m.docNumber = d.number;
        m.kind = kind;
        m.productId = productId;
        m.warehouseId = d.warehouseId;
        m.qty = signedQty;
        m.balanceAfter = bal;
        m.userId = userId;
        db.movements.add(m);
    }

    public synchronized void cancelDocument(User actor, long docId) {
        need(Perm.canCancel(actor.role));
        Document d = byId(db.documents, docId);
        if (d == null) throw new AppException("err.notfound");
        if (d.status != DocStatus.POSTED) throw new AppException("err.alreadycancelled");
        if (d.type == DocType.RECEIPT) {
            Map<Long, Double> need = new HashMap<>();
            for (Line l : d.lines) need.merge(l.productId, l.qty, Double::sum);
            for (Map.Entry<Long, Double> e : need.entrySet()) {
                if (round(stockOf(d.warehouseId, e.getKey())) < round(e.getValue()))
                    throw new AppException("err.cancelstock", bi(byId(db.products, e.getKey())));
            }
        }
        for (Line l : d.lines) {
            move(d, d.type == DocType.RECEIPT ? MoveKind.REVERSE_RECEIPT : MoveKind.REVERSE_ISSUE, l.productId,
                    d.type == DocType.RECEIPT ? -l.qty : l.qty, actor.id);
        }
        d.status = DocStatus.CANCELLED;
        log(actor.username, "DOC_CANCEL", d.number);
        persist();
    }

    // ================================================================ reports
    private String statusOf(double qty, double min, boolean ar) {
        if (qty <= 0) return I18n.t(ar, "st.out");
        if (qty < min) return I18n.t(ar, "st.low");
        return I18n.t(ar, "st.ok");
    }

    public synchronized Table stockReport(boolean ar, long warehouseId) {
        Table t = new Table(I18n.t(ar, "col.code"), I18n.t(ar, "col.product"), I18n.t(ar, "col.category"),
                I18n.t(ar, "col.warehouse"), I18n.t(ar, "col.unit"), I18n.t(ar, "col.qty"), I18n.t(ar, "col.min"),
                I18n.t(ar, "col.value"), I18n.t(ar, "col.status"));
        for (Warehouse w : db.warehouses) {
            if (warehouseId != 0 && w.id != warehouseId) continue;
            for (Product p : db.products) {
                Double q = db.stock.get(Database.stockKey(w.id, p.id));
                if (q == null) continue;
                Category c = byId(db.categories, p.categoryId);
                t.add(p.code, p.name(ar), c == null ? "-" : c.name(ar), w.name(ar), I18n.t(ar, "unit." + p.unit), q, p.minStock,
                        round(q * p.price), statusOf(q, p.minStock, ar));
            }
        }
        return t;
    }

    public synchronized Table lowStockReport(boolean ar) {
        Table t = new Table(I18n.t(ar, "col.code"), I18n.t(ar, "col.product"), I18n.t(ar, "col.category"),
                I18n.t(ar, "col.unit"), I18n.t(ar, "col.qty"), I18n.t(ar, "col.min"), I18n.t(ar, "col.status"));
        for (Product p : db.products) {
            if (!p.active) continue;
            double q = totalStock(p.id);
            if (q < p.minStock || q <= 0) {
                Category c = byId(db.categories, p.categoryId);
                t.add(p.code, p.name(ar), c == null ? "-" : c.name(ar), I18n.t(ar, "unit." + p.unit), q, p.minStock, statusOf(q, p.minStock, ar));
            }
        }
        return t;
    }

    public synchronized Table movementsReport(boolean ar, LocalDate from, LocalDate to, long warehouseId) {
        Table t = new Table(I18n.t(ar, "col.date"), I18n.t(ar, "col.number"), I18n.t(ar, "col.kind"), I18n.t(ar, "col.product"),
                I18n.t(ar, "col.warehouse"), I18n.t(ar, "col.qtychange"), I18n.t(ar, "col.balance"), I18n.t(ar, "col.user"));
        for (int i = db.movements.size() - 1; i >= 0; i--) {
            Movement m = db.movements.get(i);
            LocalDate d = m.time.toLocalDate();
            if ((from != null && d.isBefore(from)) || (to != null && d.isAfter(to))) continue;
            if (warehouseId != 0 && m.warehouseId != warehouseId) continue;
            Product p = byId(db.products, m.productId);
            Warehouse w = byId(db.warehouses, m.warehouseId);
            User u = byId(db.users, m.userId);
            t.add(m.time.toLocalDate().toString() + " " + String.format("%02d:%02d", m.time.getHour(), m.time.getMinute()),
                    m.docNumber, I18n.t(ar, "mv." + m.kind), p == null ? "-" : p.name(ar), w == null ? "-" : w.name(ar),
                    m.qty, m.balanceAfter, u == null ? "-" : u.fullName);
        }
        return t;
    }

    public synchronized Table documentsReport(boolean ar, DocType type, LocalDate from, LocalDate to) {
        Table t = new Table(I18n.t(ar, "col.number"), I18n.t(ar, "col.date"),
                I18n.t(ar, type == DocType.RECEIPT ? "col.supplier" : "col.customer"), I18n.t(ar, "col.warehouse"),
                I18n.t(ar, "col.items"), I18n.t(ar, "col.total"), I18n.t(ar, "col.status"));
        for (Document d : documents(type)) {
            if ((from != null && d.date.isBefore(from)) || (to != null && d.date.isAfter(to))) continue;
            Warehouse w = byId(db.warehouses, d.warehouseId);
            t.add(d.number, d.date.toString(), partyName(d, ar), w == null ? "-" : w.name(ar), d.lines.size(), d.total(),
                    I18n.t(ar, "doc." + d.status));
        }
        return t;
    }

    public synchronized Table valuationReport(boolean ar) {
        Table t = new Table(I18n.t(ar, "col.category"), I18n.t(ar, "col.items"), I18n.t(ar, "col.qty"), I18n.t(ar, "col.value"));
        for (Category c : db.categories) {
            int items = 0;
            double qty = 0, val = 0;
            for (Product p : db.products) {
                if (p.categoryId != c.id) continue;
                double q = totalStock(p.id);
                items++;
                qty += q;
                val += q * p.price;
            }
            t.add(c.name(ar), items, round(qty), round(val));
        }
        return t;
    }

    public synchronized Table auditReport(boolean ar) {
        Table t = new Table(I18n.t(ar, "col.time"), I18n.t(ar, "col.user"), I18n.t(ar, "col.action"), I18n.t(ar, "col.details"));
        for (AuditEntry a : auditLog()) {
            t.add(a.time.toLocalDate() + " " + String.format("%02d:%02d:%02d", a.time.getHour(), a.time.getMinute(), a.time.getSecond()),
                    a.username, a.action, a.details);
        }
        return t;
    }

    public synchronized Table report(String type, boolean ar, LocalDate from, LocalDate to, long warehouseId) {
        switch (type == null ? "" : type) {
            case "STOCK": return stockReport(ar, warehouseId);
            case "LOW": return lowStockReport(ar);
            case "MOVEMENTS": return movementsReport(ar, from, to, warehouseId);
            case "RECEIPTS": return documentsReport(ar, DocType.RECEIPT, from, to);
            case "ISSUES": return documentsReport(ar, DocType.ISSUE, from, to);
            case "VALUATION": return valuationReport(ar);
            default: throw new AppException("err.badrequest");
        }
    }

    // ================================================================ dashboard
    public synchronized Map<String, Object> dashboard(boolean ar) {
        Map<String, Object> m = new LinkedHashMap<>();
        double value = 0;
        int low = 0, out = 0;
        for (Product p : db.products) {
            double q = totalStock(p.id);
            value += q * p.price;
            if (p.active) {
                if (q <= 0) out++;
                else if (q < p.minStock) low++;
            }
        }
        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);
        int rc = 0, is = 0;
        double rv = 0, iv = 0;
        double[] recDay = new double[7], issDay = new double[7];
        List<String> labels = new ArrayList<>();
        for (int i = 6; i >= 0; i--) labels.add(today.minusDays(i).toString().substring(5));
        for (Document d : db.documents) {
            if (d.status != DocStatus.POSTED) continue;
            if (!d.date.isBefore(monthStart)) {
                if (d.type == DocType.RECEIPT) { rc++; rv += d.total(); } else { is++; iv += d.total(); }
            }
            long ago = java.time.temporal.ChronoUnit.DAYS.between(d.date, today);
            if (ago >= 0 && ago < 7) {
                int idx = 6 - (int) ago;
                if (d.type == DocType.RECEIPT) recDay[idx] += d.total(); else issDay[idx] += d.total();
            }
        }
        m.put("products", db.products.size());
        m.put("suppliers", db.suppliers.size());
        m.put("customers", db.customers.size());
        m.put("warehouses", db.warehouses.size());
        m.put("stockValue", round(value));
        m.put("lowCount", low);
        m.put("outCount", out);
        m.put("receiptsMonth", rc);
        m.put("receiptsMonthValue", round(rv));
        m.put("issuesMonth", is);
        m.put("issuesMonthValue", round(iv));
        m.put("labels", labels);
        m.put("receiptsDaily", recDay);
        m.put("issuesDaily", issDay);
        List<Map<String, Object>> recent = new ArrayList<>();
        List<Document> all = new ArrayList<>(db.documents);
        all.sort((a, b) -> Long.compare(b.id, a.id));
        for (Document d : all.subList(0, Math.min(8, all.size()))) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", d.id);
            r.put("number", d.number);
            r.put("type", d.type);
            r.put("date", d.date);
            r.put("party", partyName(d, ar));
            r.put("total", d.total());
            r.put("status", d.status);
            recent.add(r);
        }
        m.put("recent", recent);
        m.put("lowStock", lowStockReport(ar));
        return m;
    }

    // ================================================================ demo data
    private void seed() {
        User admin = newUser("admin", "System Administrator / مدير النظام", "admin123", Role.ADMIN);
        newUser("manager", "Warehouse Manager / مدير المخازن", "manager123", Role.MANAGER);
        newUser("store", "Storekeeper / أمين المخزن", "store123", Role.STOREKEEPER);
        newUser("viewer", "Auditor / مراجع", "viewer123", Role.VIEWER);

        String[][] cats = {{"إلكترونيات", "Electronics"}, {"أدوات مكتبية", "Office Supplies"}, {"مواد غذائية", "Food & Beverage"},
                {"أدوات نظافة", "Cleaning Supplies"}, {"قطع غيار", "Spare Parts"}};
        for (String[] c : cats) {
            Category x = new Category();
            x.nameAr = c[0];
            x.nameEn = c[1];
            upsert("category", db.categories, x);
        }
        Object[][] prods = {
                {"EL-001", "لابتوب ديل 15 بوصة", "Dell Laptop 15\"", 1, "PCS", 5.0, 18500.0},
                {"EL-002", "طابعة ليزر HP", "HP Laser Printer", 1, "PCS", 3.0, 6200.0},
                {"EL-003", "ماوس لاسلكي", "Wireless Mouse", 1, "PCS", 20.0, 250.0},
                {"OF-001", "ورق A4 (كرتونة)", "A4 Paper (Carton)", 2, "CARTON", 15.0, 420.0},
                {"OF-002", "أقلام حبر جاف", "Ballpoint Pens", 2, "BOX", 30.0, 60.0},
                {"FD-001", "سكر", "Sugar", 3, "KG", 100.0, 28.0},
                {"FD-002", "زيت طعام", "Cooking Oil", 3, "LITER", 80.0, 65.0},
                {"CL-001", "منظف أرضيات", "Floor Cleaner", 4, "LITER", 25.0, 45.0},
                {"SP-001", "فلتر زيت", "Oil Filter", 5, "PCS", 10.0, 180.0},
                {"SP-002", "بطارية سيارة", "Car Battery", 5, "PCS", 6.0, 2300.0}};
        for (Object[] r : prods) {
            Product p = new Product();
            p.code = (String) r[0];
            p.nameAr = (String) r[1];
            p.nameEn = (String) r[2];
            p.categoryId = ((Integer) r[3]).longValue();
            p.unit = (String) r[4];
            p.minStock = (Double) r[5];
            p.price = (Double) r[6];
            upsert("product", db.products, p);
        }
        String[][] sups = {{"شركة النيل للتوريدات", "Nile Trading Co.", "+20 100 111 2222", "nile@example.com", "Cairo"},
                {"الدلتا للتجارة", "Delta Commerce", "+20 100 333 4444", "delta@example.com", "Mansoura"},
                {"التقنية الحديثة", "Modern Tech", "+20 100 555 6666", "mtech@example.com", "Alexandria"}};
        for (String[] s : sups) {
            Supplier x = new Supplier();
            x.name = s[0] + " / " + s[1];
            x.phone = s[2];
            x.email = s[3];
            x.address = s[4];
            upsert("supplier", db.suppliers, x);
        }
        String[][] cus = {{"قسم الحسابات", "Accounting Dept."}, {"قسم الصيانة", "Maintenance Dept."}, {"فرع القاهرة", "Cairo Branch"}};
        for (String[] s : cus) {
            Customer x = new Customer();
            x.name = s[0] + " / " + s[1];
            x.phone = "+20 2 5555 000" + db.customers.size();
            upsert("customer", db.customers, x);
        }
        String[][] whs = {{"WH-MAIN", "المخزن الرئيسي", "Main Warehouse", "Cairo"}, {"WH-02", "مخزن القطع", "Parts Warehouse", "Giza"}};
        for (String[] s : whs) {
            Warehouse w = new Warehouse();
            w.code = s[0];
            w.nameAr = s[1];
            w.nameEn = s[2];
            w.location = s[3];
            upsert("warehouse", db.warehouses, w);
        }
        LocalDate today = LocalDate.now();
        createDocument(admin, DocType.RECEIPT, today.minusDays(6), 1, 1, "INV-1001", "Initial stock",
                List.of(new Line(1, 12, 18000), new Line(2, 6, 6000), new Line(3, 60, 240), new Line(4, 40, 410), new Line(5, 80, 55)));
        createDocument(admin, DocType.RECEIPT, today.minusDays(4), 2, 1, "INV-2040", "",
                List.of(new Line(6, 400, 27), new Line(7, 200, 62), new Line(8, 90, 42)));
        createDocument(admin, DocType.RECEIPT, today.minusDays(3), 3, 2, "INV-3300", "",
                List.of(new Line(9, 40, 170), new Line(10, 14, 2200)));
        createDocument(admin, DocType.ISSUE, today.minusDays(2), 1, 1, "REQ-17", "Monthly request",
                List.of(new Line(1, 4, 18500), new Line(3, 45, 250), new Line(4, 30, 420)));
        createDocument(admin, DocType.ISSUE, today.minusDays(1), 2, 2, "REQ-18", "",
                List.of(new Line(9, 32, 180), new Line(10, 9, 2300)));
        createDocument(admin, DocType.ISSUE, today, 3, 1, "REQ-19", "",
                List.of(new Line(6, 150, 28), new Line(7, 130, 65)));
        db.audit.clear();
        log("system", "SYSTEM_INIT", "Demo data created");
        persist();
    }

    private User newUser(String username, String fullName, String password, Role role) {
        User u = new User();
        u.username = username;
        u.fullName = fullName;
        u.role = role;
        u.salt = Security.newSalt();
        u.passwordHash = Security.hash(password, u.salt);
        upsert("user", db.users, u);
        return u;
    }
}
