package com.supplyflow.web;

import com.supplyflow.core.*;
import com.supplyflow.core.Models.*;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

/** Embedded HTTP server: serves the mobile web app (static files) and a JSON API on top of {@link AppService}. */
public final class WebServer {
    private static final long SESSION_MS = 8L * 60 * 60 * 1000;
    private static final int MAX_BODY = 1_000_000;
    private static final Set<String> STATIC = Set.of("index.html", "app.js", "style.css", "manifest.json", "icon.svg");

    private final AppService svc;
    private final HttpServer server;
    private final Map<String, long[]> sessions = new ConcurrentHashMap<>(); // token -> {userId, expires}

    public WebServer(AppService svc, int port, boolean localOnly) throws IOException {
        this.svc = svc;
        HttpServer s = null;
        for (int p = port; p < port + 10 && s == null; p++) {
            try {
                s = HttpServer.create(localOnly ? new InetSocketAddress(InetAddress.getLoopbackAddress(), p) : new InetSocketAddress(p), 0);
            } catch (BindException e) {
                // try next port
            }
        }
        if (s == null) throw new IOException("No free port found starting at " + port);
        this.server = s;
        server.createContext("/", this::handle);
        server.setExecutor(Executors.newFixedThreadPool(8, r -> {
            Thread t = new Thread(r, "web-worker");
            t.setDaemon(true);
            return t;
        }));
    }

    public void start() { server.start(); }

    public void stop() { server.stop(0); }

    public int port() { return server.getAddress().getPort(); }

    // ------------------------------------------------------------------ dispatch
    private void handle(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath();
            if (path.startsWith("/api/")) api(ex, path.substring(5));
            else staticFile(ex, path);
        } catch (Exception e) {
            try {
                send(ex, 500, "application/json; charset=utf-8", "{\"error\":\"Server error\"}".getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) { }
        } finally {
            ex.close();
        }
    }

    private void staticFile(HttpExchange ex, String path) throws IOException {
        if (!"GET".equals(ex.getRequestMethod()) && !"HEAD".equals(ex.getRequestMethod())) { send(ex, 405, "text/plain", new byte[0]); return; }
        String name = "/".equals(path) ? "index.html" : path.substring(1);
        if (!STATIC.contains(name)) { send(ex, 404, "text/plain; charset=utf-8", "Not found".getBytes(StandardCharsets.UTF_8)); return; }
        byte[] data;
        try (InputStream in = WebServer.class.getResourceAsStream("/web/" + name)) {
            if (in == null) { send(ex, 404, "text/plain", new byte[0]); return; }
            data = in.readAllBytes();
        }
        String type = name.endsWith(".html") ? "text/html; charset=utf-8" : name.endsWith(".js") ? "application/javascript; charset=utf-8"
                : name.endsWith(".css") ? "text/css; charset=utf-8" : name.endsWith(".json") ? "application/manifest+json; charset=utf-8" : "image/svg+xml";
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        if (name.equals("index.html")) {
            ex.getResponseHeaders().set("Content-Security-Policy",
                    "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; frame-src about:; object-src 'none'; base-uri 'none'");
        }
        send(ex, 200, type, data);
    }

    private void send(HttpExchange ex, int status, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ex.getResponseHeaders().set("X-Frame-Options", "SAMEORIGIN");
        ex.getResponseHeaders().set("Referrer-Policy", "no-referrer");
        boolean head = "HEAD".equals(ex.getRequestMethod());
        ex.sendResponseHeaders(status, head || body.length == 0 ? -1 : body.length);
        if (!head && body.length > 0) {
            try (OutputStream os = ex.getResponseBody()) { os.write(body); }
        }
    }

    private void json(HttpExchange ex, int status, Object o) throws IOException {
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        send(ex, status, "application/json; charset=utf-8", Json.stringify(o).getBytes(StandardCharsets.UTF_8));
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    private Map<String, Object> body(HttpExchange ex) throws IOException {
        byte[] b = ex.getRequestBody().readNBytes(MAX_BODY + 1);
        if (b.length > MAX_BODY) throw new AppException(413, "err.badrequest");
        if (b.length == 0) return new HashMap<>();
        try {
            return Json.parseObject(new String(b, StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            throw new AppException("err.badrequest");
        }
    }

    private static Map<String, String> query(HttpExchange ex) {
        Map<String, String> q = new HashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null) return q;
        for (String part : raw.split("&")) {
            int i = part.indexOf('=');
            try {
                String k = java.net.URLDecoder.decode(i < 0 ? part : part.substring(0, i), "UTF-8");
                String v = i < 0 ? "" : java.net.URLDecoder.decode(part.substring(i + 1), "UTF-8");
                q.put(k, v);
            } catch (UnsupportedEncodingException ignored) { }
        }
        return q;
    }

    private User auth(HttpExchange ex) {
        String token = ex.getRequestHeaders().getFirst("X-Token");
        long[] s = token == null ? null : sessions.get(token);
        if (s == null || s[1] < System.currentTimeMillis()) {
            if (token != null) sessions.remove(token);
            throw new AppException(401, "err.unauth");
        }
        User u = svc.user(s[0]);
        if (u == null || !u.active) throw new AppException(401, "err.unauth");
        s[1] = System.currentTimeMillis() + SESSION_MS;
        return u;
    }

    // ------------------------------------------------------------------ API
    private void api(HttpExchange ex, String route) throws IOException {
        String lang = ex.getRequestHeaders().getFirst("X-Lang");
        boolean ar = !"en".equalsIgnoreCase(lang);
        try {
            String method = ex.getRequestMethod();
            String[] seg = route.split("/");
            String r0 = seg.length > 0 ? seg[0] : "";
            if (r0.equals("i18n") && method.equals("GET")) {
                json(ex, 200, map("en", I18n.dictionary(false), "ar", I18n.dictionary(true)));
                return;
            }
            if (r0.equals("login") && method.equals("POST")) {
                Map<String, Object> b = body(ex);
                User u = svc.login(Json.str(b.get("username")), Json.str(b.get("password")));
                long now = System.currentTimeMillis();
                sessions.values().removeIf(v -> v[1] < now);
                String token = Security.newToken();
                sessions.put(token, new long[]{u.id, now + SESSION_MS});
                json(ex, 200, map("token", token, "user", userMap(u)));
                return;
            }
            User me = auth(ex);
            switch (r0) {
                case "logout":
                    sessions.remove(ex.getRequestHeaders().getFirst("X-Token"));
                    json(ex, 200, map("ok", true));
                    return;
                case "me":
                    json(ex, 200, userMap(me));
                    return;
                case "dashboard":
                    json(ex, 200, svc.dashboard(ar));
                    return;
                case "master":
                    json(ex, 200, map("categories", svc.categories(), "products", svc.products(), "suppliers", svc.suppliers(),
                            "customers", svc.customers(), "warehouses", svc.warehouses(), "stock", svc.stockRows()));
                    return;
                case "report": {
                    Map<String, String> q = query(ex);
                    LocalDate from = q.getOrDefault("from", "").isEmpty() ? null : parseDate(q.get("from"));
                    LocalDate to = q.getOrDefault("to", "").isEmpty() ? null : parseDate(q.get("to"));
                    long wid = q.getOrDefault("warehouseId", "").isEmpty() ? 0 : Long.parseLong(q.get("warehouseId"));
                    json(ex, 200, svc.report(q.get("type"), ar, from, to, wid));
                    return;
                }
                case "documents":
                    documents(ex, me, seg, ar);
                    return;
                case "products": case "categories": case "suppliers": case "customers": case "warehouses":
                    master(ex, me, r0, seg);
                    return;
                default:
                    throw new AppException(404, "err.notfound");
            }
        } catch (AppException e) {
            json(ex, e.status, map("error", e.message(ar)));
        } catch (NumberFormatException e) {
            json(ex, 400, map("error", I18n.t(ar, "err.badrequest")));
        }
    }

    private static LocalDate parseDate(String s) {
        try {
            return LocalDate.parse(s);
        } catch (RuntimeException e) {
            throw new AppException("err.date");
        }
    }

    private Map<String, Object> userMap(User u) {
        return map("id", u.id, "username", u.username, "fullName", u.fullName, "role", u.role,
                "canPost", Perm.canPost(u.role), "canCancel", Perm.canCancel(u.role), "canEditMaster", Perm.canEditMaster(u.role));
    }

    private Map<String, Object> docMap(Document d, boolean ar) {
        List<Map<String, Object>> lines = new ArrayList<>();
        for (Line l : d.lines) lines.add(map("productId", l.productId, "qty", l.qty, "unitPrice", l.unitPrice, "total", l.total()));
        Warehouse w = svc.warehouse(d.warehouseId);
        User u = svc.user(d.userId);
        return map("id", d.id, "number", d.number, "type", d.type, "date", d.date, "partyId", d.partyId, "partyName", svc.partyName(d, ar),
                "warehouseId", d.warehouseId, "warehouseName", w == null ? "-" : w.name(ar), "reference", d.reference, "notes", d.notes,
                "userName", u == null ? "-" : u.fullName, "status", d.status, "total", d.total(), "lines", lines);
    }

    private void documents(HttpExchange ex, User me, String[] seg, boolean ar) throws IOException {
        String method = ex.getRequestMethod();
        if (seg.length == 1 && method.equals("GET")) {
            DocType type = parseType(query(ex).get("type"));
            List<Map<String, Object>> out = new ArrayList<>();
            for (Document d : svc.documents(type)) out.add(docMap(d, ar));
            json(ex, 200, out);
        } else if (seg.length == 1 && method.equals("POST")) {
            Map<String, Object> b = body(ex);
            List<Line> lines = new ArrayList<>();
            Object raw = b.get("lines");
            if (raw instanceof List) {
                for (Object o : (List<?>) raw) {
                    if (!(o instanceof Map)) throw new AppException("err.badrequest");
                    Map<?, ?> m = (Map<?, ?>) o;
                    lines.add(new Line(Json.lng(m.get("productId")), Json.num(m.get("qty")), Json.num(m.get("unitPrice"))));
                }
            }
            Document d = svc.createDocument(me, parseType(Json.str(b.get("type"))), parseDate(Json.str(b.get("date"))), Json.lng(b.get("partyId")),
                    Json.lng(b.get("warehouseId")), Json.str(b.get("reference")), Json.str(b.get("notes")), lines);
            json(ex, 200, docMap(d, ar));
        } else if (seg.length == 3 && method.equals("POST") && seg[2].equals("cancel")) {
            svc.cancelDocument(me, Long.parseLong(seg[1]));
            json(ex, 200, docMap(svc.document(Long.parseLong(seg[1])), ar));
        } else if (seg.length == 3 && method.equals("GET") && seg[2].equals("print")) {
            Document d = svc.document(Long.parseLong(seg[1]));
            if (d == null) throw new AppException(404, "err.notfound");
            ex.getResponseHeaders().set("Cache-Control", "no-store");
            send(ex, 200, "text/html; charset=utf-8", Printer.voucher(svc, d, ar, false).getBytes(StandardCharsets.UTF_8));
        } else {
            throw new AppException(404, "err.notfound");
        }
    }

    private static DocType parseType(String s) {
        try {
            return DocType.valueOf(s == null ? "" : s);
        } catch (IllegalArgumentException e) {
            throw new AppException("err.badrequest");
        }
    }

    private void master(HttpExchange ex, User me, String table, String[] seg) throws IOException {
        String method = ex.getRequestMethod();
        if (method.equals("POST") && seg.length == 1) {
            Map<String, Object> b = body(ex);
            switch (table) {
                case "products": { Product x = new Product(); Json.fill(x, b); svc.saveProduct(me, x); json(ex, 200, x); break; }
                case "categories": { Category x = new Category(); Json.fill(x, b); svc.saveCategory(me, x); json(ex, 200, x); break; }
                case "suppliers": { Supplier x = new Supplier(); Json.fill(x, b); svc.saveSupplier(me, x); json(ex, 200, x); break; }
                case "customers": { Customer x = new Customer(); Json.fill(x, b); svc.saveCustomer(me, x); json(ex, 200, x); break; }
                default: { Warehouse x = new Warehouse(); Json.fill(x, b); svc.saveWarehouse(me, x); json(ex, 200, x); }
            }
        } else if (method.equals("DELETE") && seg.length == 2) {
            long id = Long.parseLong(seg[1]);
            switch (table) {
                case "products": svc.deleteProduct(me, id); break;
                case "categories": svc.deleteCategory(me, id); break;
                case "suppliers": svc.deleteSupplier(me, id); break;
                case "customers": svc.deleteCustomer(me, id); break;
                default: svc.deleteWarehouse(me, id);
            }
            json(ex, 200, map("ok", true));
        } else {
            throw new AppException(404, "err.notfound");
        }
    }
}
