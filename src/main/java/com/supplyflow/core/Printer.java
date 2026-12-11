package com.supplyflow.core;

import com.supplyflow.core.Models.*;

/** Builds a printable HTML voucher for a receiving or supply note. */
public final class Printer {
    private Printer() {}

    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String num(double v) {
        String s = String.format(java.util.Locale.US, "%,.3f", v);
        s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s;
    }

    private static String money(double v) { return String.format(java.util.Locale.US, "%,.2f", v); }

    public static String voucher(AppService svc, Document d, boolean ar) { return voucher(svc, d, ar, true); }

    public static String voucher(AppService svc, Document d, boolean ar, boolean printButton) {
        boolean rc = d.type == DocType.RECEIPT;
        Warehouse w = svc.warehouse(d.warehouseId);
        User u = svc.user(d.userId);
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"").append(ar ? "ar" : "en").append("\" dir=\"").append(ar ? "rtl" : "ltr").append("\"><head><meta charset=\"utf-8\">");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>").append(esc(d.number)).append("</title><style>");
        sb.append("body{font-family:'Segoe UI',Tahoma,Arial,sans-serif;margin:0;padding:24px;color:#0f172a;background:#fff}");
        sb.append(".head{display:flex;justify-content:space-between;align-items:center;border-bottom:3px solid #2563eb;padding-bottom:12px;margin-bottom:16px}");
        sb.append("h1{margin:0;font-size:22px;color:#1e3a8a}.sub{color:#64748b;font-size:13px}");
        sb.append(".grid{display:grid;grid-template-columns:1fr 1fr;gap:8px 24px;margin-bottom:16px;font-size:14px}.grid b{color:#475569}");
        sb.append("table{width:100%;border-collapse:collapse;font-size:14px}th{background:#e8eef7;text-align:start;padding:8px;border:1px solid #cbd5e1}");
        sb.append("td{padding:8px;border:1px solid #cbd5e1}td.n{text-align:center}tfoot td{font-weight:700;background:#f8fafc}");
        sb.append(".sign{display:flex;justify-content:space-between;margin-top:56px;font-size:13px;color:#475569}.sign div{width:30%;border-top:1px solid #94a3b8;padding-top:6px;text-align:center}");
        sb.append(".st{display:inline-block;padding:2px 10px;border-radius:99px;font-size:12px;color:#fff;background:").append(d.status == DocStatus.POSTED ? "#16a34a" : "#dc2626").append("}");
        sb.append("button{margin-top:18px;padding:10px 22px;border:0;border-radius:8px;background:#2563eb;color:#fff;font-size:14px;cursor:pointer}");
        sb.append("@media print{button{display:none}body{padding:0}}</style></head><body>");
        sb.append("<div class=\"head\"><div><h1>").append(esc(I18n.t(ar, rc ? "voucher.receipt" : "voucher.issue"))).append("</h1><div class=\"sub\">")
                .append(esc(I18n.t(ar, "app.name"))).append(" — ").append(esc(I18n.t(ar, "app.fullname"))).append("</div></div>");
        sb.append("<div><div style=\"font-size:20px;font-weight:700\">").append(esc(d.number)).append("</div><span class=\"st\">")
                .append(esc(I18n.t(ar, "doc." + d.status))).append("</span></div></div>");
        sb.append("<div class=\"grid\">");
        sb.append("<div><b>").append(esc(I18n.t(ar, "col.date"))).append(":</b> ").append(d.date).append("</div>");
        sb.append("<div><b>").append(esc(I18n.t(ar, rc ? "col.supplier" : "col.customer"))).append(":</b> ").append(esc(svc.partyName(d, ar))).append("</div>");
        sb.append("<div><b>").append(esc(I18n.t(ar, "col.warehouse"))).append(":</b> ").append(esc(w == null ? "-" : w.name(ar))).append("</div>");
        sb.append("<div><b>").append(esc(I18n.t(ar, "lbl.reference"))).append(":</b> ").append(esc(d.reference.isEmpty() ? "-" : d.reference)).append("</div>");
        sb.append("<div><b>").append(esc(I18n.t(ar, "col.user"))).append(":</b> ").append(esc(u == null ? "-" : u.fullName)).append("</div>");
        sb.append("<div><b>").append(esc(I18n.t(ar, "lbl.notes"))).append(":</b> ").append(esc(d.notes.isEmpty() ? "-" : d.notes)).append("</div>");
        sb.append("</div><table><thead><tr><th>#</th><th>").append(esc(I18n.t(ar, "col.code"))).append("</th><th>")
                .append(esc(I18n.t(ar, "col.product"))).append("</th><th>").append(esc(I18n.t(ar, "col.unit"))).append("</th><th>")
                .append(esc(I18n.t(ar, "col.qty"))).append("</th><th>").append(esc(I18n.t(ar, "col.price"))).append("</th><th>")
                .append(esc(I18n.t(ar, "col.total"))).append("</th></tr></thead><tbody>");
        int i = 1;
        for (Line l : d.lines) {
            Product p = svc.product(l.productId);
            sb.append("<tr><td class=\"n\">").append(i++).append("</td><td>").append(esc(p == null ? "-" : p.code)).append("</td><td>")
                    .append(esc(p == null ? "-" : p.name(ar))).append("</td><td>").append(esc(p == null ? "-" : I18n.t(ar, "unit." + p.unit)))
                    .append("</td><td class=\"n\">").append(num(l.qty)).append("</td><td class=\"n\">").append(money(l.unitPrice))
                    .append("</td><td class=\"n\">").append(money(l.total())).append("</td></tr>");
        }
        sb.append("</tbody><tfoot><tr><td colspan=\"6\">").append(esc(I18n.t(ar, "col.total"))).append("</td><td class=\"n\">")
                .append(money(d.total())).append("</td></tr></tfoot></table>");
        sb.append("<div class=\"sign\"><div>").append(esc(I18n.t(ar, "voucher.storekeeper"))).append("</div><div>")
                .append(esc(I18n.t(ar, rc ? "voucher.supplierSign" : "voucher.receiverSign"))).append("</div><div>")
                .append(esc(I18n.t(ar, "voucher.manager"))).append("</div></div>");
        if (printButton) sb.append("<button onclick=\"window.print()\">").append(esc(I18n.t(ar, "btn.print"))).append("</button>");
        sb.append("</body></html>");
        return sb.toString();
    }
}
