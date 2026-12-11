package com.supplyflow.desktop;

import com.supplyflow.core.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.Map;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** KPI cards, 7-day chart, low stock list and recent documents. */
public class DashboardPanel extends JPanel implements Refreshable {
    private final AppService svc;
    private final JPanel kpis = new JPanel(new GridLayout(1, 5, 14, 0));
    private final BarChart chart = new BarChart();
    private final DataTable low = new DataTable();
    private final DataTable recent = new DataTable();

    public DashboardPanel(AppService svc, Models.User user) {
        super(new BorderLayout(0, 14));
        this.svc = svc;
        setBackground(Ui.BG);
        setBorder(new EmptyBorder(18, 22, 18, 22));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Ui.title(Ui.t("nav.dashboard")), BorderLayout.LINE_START);
        head.add(Ui.muted(Ui.t("lbl.welcome") + ", " + user.fullName.split(" / ")[I18n.isAr() && user.fullName.contains(" / ") ? 1 : 0]), BorderLayout.LINE_END);

        kpis.setOpaque(false);
        kpis.setPreferredSize(new Dimension(100, 104));
        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setOpaque(false);
        top.add(head, BorderLayout.PAGE_START);
        top.add(kpis, BorderLayout.CENTER);
        add(top, BorderLayout.PAGE_START);

        JPanel chartCard = Ui.card();
        chartCard.add(Ui.bold(Ui.t("lbl.last7")), BorderLayout.PAGE_START);
        chartCard.add(chart, BorderLayout.CENTER);
        JPanel lowCard = Ui.card();
        lowCard.add(Ui.bold(Ui.t("rep.low")), BorderLayout.PAGE_START);
        lowCard.add(Ui.scroll(low), BorderLayout.CENTER);
        JPanel recentCard = Ui.card();
        recentCard.add(Ui.bold(Ui.t("lbl.recent")), BorderLayout.PAGE_START);
        recentCard.add(Ui.scroll(recent), BorderLayout.CENTER);

        JPanel row1 = new JPanel(new GridLayout(1, 2, 14, 0));
        row1.setOpaque(false);
        row1.add(chartCard);
        row1.add(lowCard);
        JPanel mid = new JPanel(new GridLayout(2, 1, 0, 14));
        mid.setOpaque(false);
        mid.add(row1);
        mid.add(recentCard);
        add(mid, BorderLayout.CENTER);
        refresh();
    }

    private JComponent kpi(String title, String value, String sub, Color accent) {
        JPanel c = Ui.card();
        c.setLayout(new GridLayout(3, 1));
        c.add(Ui.muted(title));
        JLabel v = new JLabel(value);
        v.setFont(Ui.font(Font.BOLD, 24f));
        v.setForeground(accent);
        c.add(v);
        c.add(Ui.muted(sub));
        return c;
    }

    @SuppressWarnings("unchecked")
    @Override
    public void refresh() {
        boolean ar = I18n.isAr();
        Map<String, Object> d = svc.dashboard(ar);
        kpis.removeAll();
        kpis.add(kpi(Ui.t("kpi.products"), String.valueOf(d.get("products")), Ui.t("nav.suppliers") + ": " + d.get("suppliers"), Ui.PRIMARY));
        kpis.add(kpi(Ui.t("kpi.value"), Ui.money((Double) d.get("stockValue")), Ui.t("kpi.valueSub"), Ui.NAVY));
        kpis.add(kpi(Ui.t("kpi.receipts"), String.valueOf(d.get("receiptsMonth")), Ui.money((Double) d.get("receiptsMonthValue")), Ui.OK));
        kpis.add(kpi(Ui.t("kpi.issues"), String.valueOf(d.get("issuesMonth")), Ui.money((Double) d.get("issuesMonthValue")), Ui.ACCENT));
        kpis.add(kpi(Ui.t("kpi.low"), String.valueOf((Integer) d.get("lowCount") + (Integer) d.get("outCount")),
                Ui.t("st.out") + ": " + d.get("outCount"), Ui.DANGER));
        kpis.revalidate();
        kpis.repaint();
        chart.set((List<String>) d.get("labels"), (double[]) d.get("receiptsDaily"), (double[]) d.get("issuesDaily"));
        Table full = (Table) d.get("lowStock");
        Table lt = new Table(full.headers.get(1), full.headers.get(4), full.headers.get(5), full.headers.get(6));
        for (List<Object> r : full.rows) lt.add(r.get(1), r.get(4), r.get(5), r.get(6));
        low.setData(lt);
        Table t = new Table(Ui.t("col.number"), Ui.t("col.date"), Ui.t("col.party"), Ui.t("col.total"), Ui.t("col.status"));
        for (Map<String, Object> r : (List<Map<String, Object>>) d.get("recent")) {
            t.add(r.get("number"), String.valueOf(r.get("date")), r.get("party"), r.get("total"), Ui.t("doc." + r.get("status")));
        }
        recent.setData(t);
    }

    /** Grouped bar chart (receipts vs issues per day). */
    private static final class BarChart extends JComponent {
        private List<String> labels = java.util.Collections.emptyList();
        private double[] a = new double[0];
        private double[] b = new double[0];

        void set(List<String> l, double[] rec, double[] iss) {
            labels = l;
            a = rec;
            b = iss;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            int left = 70, bottom = 40, top = 10, right = 10;
            double max = 1;
            for (double v : a) max = Math.max(max, v);
            for (double v : b) max = Math.max(max, v);
            g.setFont(Ui.font(Font.PLAIN, 11f));
            g.setColor(Ui.BORDER);
            for (int i = 0; i <= 4; i++) {
                int y = top + (h - top - bottom) * i / 4;
                g.drawLine(left, y, w - right, y);
                g.setColor(Ui.MUTED);
                String s = Ui.num(Math.round(max * (4 - i) / 4));
                g.drawString(s, left - 6 - g.getFontMetrics().stringWidth(s), y + 4);
                g.setColor(Ui.BORDER);
            }
            int n = labels.size();
            if (n == 0) { g.dispose(); return; }
            double slot = (w - left - right) / (double) n;
            double bw = Math.min(22, slot / 3.2);
            for (int i = 0; i < n; i++) {
                double cx = left + slot * i + slot / 2;
                bar(g, cx - bw - 1, a[i], max, bw, h, top, bottom, Ui.OK);
                bar(g, cx + 1, b[i], max, bw, h, top, bottom, Ui.ACCENT);
                g.setColor(Ui.MUTED);
                int sw = g.getFontMetrics().stringWidth(labels.get(i));
                g.drawString(labels.get(i), (int) (cx - sw / 2.0), h - bottom + 16);
            }
            int lx = left;
            int ly = h - 8;
            g.setColor(Ui.OK);
            g.fillRoundRect(lx, ly - 9, 10, 10, 3, 3);
            g.setColor(Ui.MUTED);
            String s1 = Ui.t("nav.receiving");
            g.drawString(s1, lx + 14, ly);
            int x2 = lx + 14 + g.getFontMetrics().stringWidth(s1) + 20;
            g.setColor(Ui.ACCENT);
            g.fillRoundRect(x2, ly - 9, 10, 10, 3, 3);
            g.setColor(Ui.MUTED);
            g.drawString(Ui.t("nav.supply"), x2 + 14, ly);
            g.dispose();
        }

        private static void bar(Graphics2D g, double x, double v, double max, double bw, int h, int top, int bottom, Color c) {
            double bh = (h - top - bottom) * v / max;
            if (bh < 1) return;
            g.setColor(c);
            g.fill(new RoundRectangle2D.Double(x, top + (h - top - bottom) - bh, bw, bh, 5, 5));
        }
    }
}
