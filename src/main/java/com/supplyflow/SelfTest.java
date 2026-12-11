package com.supplyflow;

import com.supplyflow.core.*;
import com.supplyflow.core.Models.*;
import com.supplyflow.web.WebServer;
import java.io.*;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;

/** Built-in automated checks (run with: java -jar SupplyFlow.jar --selftest). */
public final class SelfTest {
    private static int passed, failed;

    private SelfTest() {}

    private static void check(String name, boolean ok) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "  [PASS] " : "  [FAIL] ") + name);
    }

    private static boolean throwsKey(Runnable r, String key) {
        try {
            r.run();
            return false;
        } catch (AppException e) {
            return e.key.equals(key);
        }
    }

    public static boolean run() throws Exception {
        Path dir = Files.createTempDirectory("supplyflow-test");
        System.out.println("SupplyFlow self-test (data dir: " + dir + ")");
        AppService s = new AppService(new Store(dir));

        User admin = s.login("admin", "admin123");
        User store = s.login("store", "store123");
        User viewer = s.login("viewer", "viewer123");
        User manager = s.login("manager", "manager123");
        check("login with correct password", admin.role == Role.ADMIN);
        check("wrong password rejected", throwsKey(() -> s.login("admin", "bad"), "err.login"));
        check("unknown user rejected", throwsKey(() -> s.login("nobody", "x"), "err.login"));
        for (int i = 0; i < 5; i++) { try { s.login("viewer", "bad"); } catch (AppException ignored) { } }
        check("account lockout after 5 failures", throwsKey(() -> s.login("viewer", "viewer123"), "err.locked"));

        check("seed data loaded", s.products().size() == 10 && s.warehouses().size() == 2 && !s.documents(DocType.RECEIPT).isEmpty());
        // Stock after seeding: product 1 (laptop) received 12, issued 4 in WH-MAIN -> 8
        check("seed stock correct (laptops = 8)", s.stockOf(1, 1) == 8.0);
        check("total stock sums warehouses", s.totalStock(1) == 8.0);

        // receiving
        Document r = s.createDocument(store, DocType.RECEIPT, LocalDate.now(), 1, 1, "T-1", "", List.of(new Line(1, 5, 100)));
        check("receiving increases stock", s.stockOf(1, 1) == 13.0);
        check("document number generated", r.number.startsWith("REC-"));
        // supply
        Document i = s.createDocument(store, DocType.ISSUE, LocalDate.now(), 1, 1, "T-2", "", List.of(new Line(1, 3, 100)));
        check("supply decreases stock", s.stockOf(1, 1) == 10.0);
        check("insufficient stock blocked", throwsKey(() -> s.createDocument(store, DocType.ISSUE, LocalDate.now(), 1, 1, "", "", List.of(new Line(1, 999, 1))), "err.insufficient"));
        check("duplicate lines aggregated for stock check", throwsKey(() -> s.createDocument(store, DocType.ISSUE, LocalDate.now(), 1, 1, "", "", List.of(new Line(1, 6, 1), new Line(1, 6, 1))), "err.insufficient"));
        check("stock unchanged after failed supply", s.stockOf(1, 1) == 10.0);
        check("zero quantity rejected", throwsKey(() -> s.createDocument(store, DocType.RECEIPT, LocalDate.now(), 1, 1, "", "", List.of(new Line(1, 0, 1))), "err.qty"));
        check("empty note rejected", throwsKey(() -> s.createDocument(store, DocType.RECEIPT, LocalDate.now(), 1, 1, "", "", new ArrayList<>()), "err.nolines"));
        check("viewer cannot post", throwsKey(() -> s.createDocument(viewer, DocType.RECEIPT, LocalDate.now(), 1, 1, "", "", List.of(new Line(1, 1, 1))), "err.perm"));
        check("storekeeper cannot cancel", throwsKey(() -> s.cancelDocument(store, i.id), "err.perm"));
        s.cancelDocument(manager, i.id);
        check("cancel supply restores stock", s.stockOf(1, 1) == 13.0 && s.document(i.id).status == DocStatus.CANCELLED);
        check("double cancel blocked", throwsKey(() -> s.cancelDocument(manager, i.id), "err.alreadycancelled"));
        s.createDocument(store, DocType.ISSUE, LocalDate.now(), 1, 1, "", "", List.of(new Line(1, 12, 1)));
        check("cancel receipt blocked if stock consumed", throwsKey(() -> s.cancelDocument(manager, r.id), "err.cancelstock"));

        // master data
        Product p = new Product();
        p.code = "tst-1";
        p.nameEn = "Test";
        p.categoryId = 1;
        s.saveProduct(manager, p);
        check("product saved with upper-case code", s.product(p.id).code.equals("TST-1") && s.product(p.id).nameAr.equals("Test"));
        Product dup = new Product();
        dup.code = "TST-1";
        dup.nameEn = "Dup";
        dup.categoryId = 1;
        check("duplicate product code rejected", throwsKey(() -> s.saveProduct(manager, dup), "err.duplicate"));
        check("storekeeper cannot edit master data", throwsKey(() -> s.saveProduct(store, AppService.copy(p)), "err.perm"));
        check("used product cannot be deleted", throwsKey(() -> s.deleteProduct(manager, 1), "err.inuse"));
        s.deleteProduct(manager, p.id);
        check("unused product deleted", s.product(p.id) == null);
        check("used supplier cannot be deleted", throwsKey(() -> s.deleteSupplier(manager, 1), "err.inuse"));
        check("last admin protected", throwsKey(() -> s.deleteUser(admin, admin.id), "err.selfdelete"));

        User nu = new User();
        nu.username = "newuser";
        nu.fullName = "New User";
        nu.role = Role.STOREKEEPER;
        s.saveUser(admin, nu, "secret1");
        check("new user can log in", s.login("newuser", "secret1").role == Role.STOREKEEPER);
        check("manager cannot manage users", throwsKey(() -> s.saveUser(manager, new User(), "x"), "err.perm"));

        // reports
        check("stock report has rows", !s.stockReport(true, 0).rows.isEmpty());
        check("low stock report works", s.lowStockReport(false).rows.size() >= 1);
        check("movements report works", !s.movementsReport(true, null, null, 0).rows.isEmpty());
        check("valuation report works", s.valuationReport(false).rows.size() == 5);
        check("dashboard works", ((Number) s.dashboard(true).get("products")).intValue() == 10);

        // persistence
        double before = s.stockOf(1, 1);
        AppService s2 = new AppService(new Store(dir));
        check("data persisted to disk", s2.stockOf(1, 1) == before && s2.documents(DocType.RECEIPT).size() == s.documents(DocType.RECEIPT).size());
        check("passwords are hashed", !s2.users().get(0).passwordHash.equals("admin123") && s2.users().get(0).salt.length() > 10);

        // translations
        boolean allTr = true;
        for (Role ro : Role.values()) allTr &= I18n.has("role." + ro);
        for (String u : AppService.UNITS) allTr &= I18n.has("unit." + u);
        for (MoveKind m : MoveKind.values()) allTr &= I18n.has("mv." + m);
        check("translations for enums complete", allTr);
        check("Arabic and English differ", !I18n.t(true, "nav.dashboard").equals(I18n.t(false, "nav.dashboard")));

        // JSON + HTTP API
        Map<String, Object> parsed = Json.parseObject("{\"a\":[1,2,{\"b\":\"x\\u0627\\n\"}],\"c\":true,\"d\":null}");
        check("JSON parser", ((List<?>) parsed.get("a")).size() == 3 && Boolean.TRUE.equals(parsed.get("c")));
        check("JSON hides password hash", !Json.stringify(admin).contains("passwordHash"));

        WebServer ws = new WebServer(s2, 0, true);
        ws.start();
        String base = "http://localhost:" + ws.port();
        String[] login = http("POST", base + "/api/login", "{\"username\":\"store\",\"password\":\"store123\"}", null, "en");
        check("API login", login[0].equals("200") && login[1].contains("token"));
        String token = (String) Json.parseObject(login[1]).get("token");
        check("API rejects missing token", http("GET", base + "/api/master", null, null, "en")[0].equals("401"));
        check("API master data", http("GET", base + "/api/master", null, token, "en")[1].contains("\"products\""));
        String[] doc = http("POST", base + "/api/documents",
                "{\"type\":\"ISSUE\",\"date\":\"" + LocalDate.now() + "\",\"partyId\":1,\"warehouseId\":1,\"lines\":[{\"productId\":1,\"qty\":999,\"unitPrice\":1}]}", token, "ar");
        check("API returns localized business error", doc[0].equals("400") && doc[1].contains("الرصيد غير كافٍ"));
        String[] ok = http("POST", base + "/api/documents",
                "{\"type\":\"RECEIPT\",\"date\":\"" + LocalDate.now() + "\",\"partyId\":1,\"warehouseId\":1,\"lines\":[{\"productId\":3,\"qty\":2,\"unitPrice\":240}]}", token, "en");
        check("API creates receiving note", ok[0].equals("200") && ok[1].contains("REC-"));
        long id = ((Number) Json.parseObject(ok[1]).get("id")).longValue();
        check("API voucher html", http("GET", base + "/api/documents/" + id + "/print", null, token, "ar")[1].contains("إذن استلام"));
        check("API forbids storekeeper master edit", http("POST", base + "/api/products", "{\"code\":\"X\"}", token, "en")[0].equals("403"));
        check("API static page", http("GET", base + "/", null, null, "en")[1].contains("<html"));
        check("API blocks unknown static", http("GET", base + "/../etc/passwd", null, null, "en")[0].equals("404"));
        ws.stop();

        System.out.println("\nResult: " + passed + " passed, " + failed + " failed");
        return failed == 0;
    }

    private static String[] http(String method, String url, String body, String token, String lang) throws IOException {
        HttpURLConnection c = (HttpURLConnection) java.net.URI.create(url).toURL().openConnection();
        c.setRequestMethod(method);
        c.setRequestProperty("X-Lang", lang);
        if (token != null) c.setRequestProperty("X-Token", token);
        if (body != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            try (OutputStream os = c.getOutputStream()) { os.write(body.getBytes(StandardCharsets.UTF_8)); }
        }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String text = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        return new String[]{String.valueOf(code), text};
    }
}
