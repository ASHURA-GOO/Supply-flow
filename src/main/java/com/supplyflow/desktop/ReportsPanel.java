package com.supplyflow.desktop;

import com.supplyflow.core.*;
import com.supplyflow.core.Models.Warehouse;
import java.awt.*;
import java.awt.print.PrinterException;
import java.text.MessageFormat;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Stock balances, reports and the audit trail share this screen. */
public class ReportsPanel extends JPanel implements Refreshable {
    public enum Mode { STOCK, REPORTS, AUDIT }

    private final AppService svc;
    private final Mode mode;
    private final DataTable table = new DataTable();
    private final JComboBox<CrudPanel.Choice> typeBox = new JComboBox<>();
    private final JComboBox<CrudPanel.Choice> whBox = new JComboBox<>();
    private final JTextField from = Ui.field(9);
    private final JTextField to = Ui.field(9);
    private final JLabel count = Ui.muted("");

    public ReportsPanel(AppService svc, Mode mode) {
        super(new BorderLayout(0, 12));
        this.svc = svc;
        this.mode = mode;
        setBackground(Ui.BG);
        setBorder(new EmptyBorder(18, 22, 18, 22));
        String title = Ui.t(mode == Mode.STOCK ? "nav.stock" : mode == Mode.AUDIT ? "nav.audit" : "nav.reports");
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Ui.title(title), BorderLayout.LINE_START);
        head.add(count, BorderLayout.LINE_END);

        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 4));
        tools.setOpaque(false);
        if (mode == Mode.REPORTS) {
            String[][] types = {{"STOCK", "rep.stock"}, {"LOW", "rep.low"}, {"MOVEMENTS", "rep.movements"}, {"RECEIPTS", "rep.receipts"},
                    {"ISSUES", "rep.issues"}, {"VALUATION", "rep.valuation"}};
            for (String[] t : types) typeBox.addItem(new CrudPanel.Choice(t[0], Ui.t(t[1])));
            tools.add(Ui.bold(Ui.t("lbl.report") + ":"));
            tools.add(typeBox);
            from.setText(LocalDate.now().withDayOfMonth(1).toString());
            to.setText(LocalDate.now().toString());
            tools.add(Ui.bold(Ui.t("lbl.from") + ":"));
            tools.add(from);
            tools.add(Ui.bold(Ui.t("lbl.to") + ":"));
            tools.add(to);
        }
        if (mode != Mode.AUDIT) {
            whBox.addItem(new CrudPanel.Choice("0", Ui.t("lbl.allWarehouses")));
            for (Warehouse w : svc.warehouses()) whBox.addItem(new CrudPanel.Choice(String.valueOf(w.id), w.name(I18n.isAr())));
            tools.add(Ui.bold(Ui.t("col.warehouse") + ":"));
            tools.add(whBox);
        }
        JTextField search = Ui.field(12);
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { table.filter(search.getText()); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { table.filter(search.getText()); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { table.filter(search.getText()); }
        });
        tools.add(Ui.bold(Ui.t("lbl.search") + ":"));
        tools.add(search);
        JButton run = Ui.primary(Ui.t(mode == Mode.REPORTS ? "btn.run" : "btn.refresh"));
        run.addActionListener(e -> refresh());
        JButton exp = Ui.secondary(Ui.t("btn.export"));
        exp.addActionListener(e -> table.exportCsv(this, title));
        JButton pr = Ui.secondary(Ui.t("btn.print"));
        pr.addActionListener(e -> {
            try {
                table.print(JTable.PrintMode.FIT_WIDTH, new MessageFormat(title), new MessageFormat("{0}"));
            } catch (PrinterException ex) {
                Ui.error(this, ex);
            }
        });
        tools.add(run);
        tools.add(exp);
        tools.add(pr);

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.setOpaque(false);
        top.add(head, BorderLayout.PAGE_START);
        top.add(tools, BorderLayout.CENTER);
        add(top, BorderLayout.PAGE_START);

        JPanel body = Ui.card();
        body.setBorder(new EmptyBorder(8, 8, 8, 8));
        body.add(Ui.scroll(table), BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);
        refresh();
    }

    private static LocalDate date(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        try {
            return LocalDate.parse(s.trim());
        } catch (DateTimeParseException e) {
            throw new AppException("err.date");
        }
    }

    @Override
    public void refresh() {
        try {
            boolean ar = I18n.isAr();
            long wid = whBox.getSelectedItem() == null ? 0 : Long.parseLong(((CrudPanel.Choice) whBox.getSelectedItem()).key);
            Table t;
            if (mode == Mode.STOCK) t = svc.stockReport(ar, wid);
            else if (mode == Mode.AUDIT) t = svc.auditReport(ar);
            else t = svc.report(((CrudPanel.Choice) typeBox.getSelectedItem()).key, ar, date(from.getText()), date(to.getText()), wid);
            table.setData(t);
            count.setText(Ui.t("lbl.rows") + ": " + t.rows.size());
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }
}
