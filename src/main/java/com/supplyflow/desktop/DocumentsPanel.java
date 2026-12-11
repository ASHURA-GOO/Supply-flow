package com.supplyflow.desktop;

import com.supplyflow.core.*;
import com.supplyflow.core.Models.*;
import java.awt.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Receiving notes (from suppliers) or supply notes (to customers): list, create, view, cancel, print. */
public class DocumentsPanel extends JPanel implements Refreshable {
    private final AppService svc;
    private final User user;
    private final DocType type;
    private final DataTable table = new DataTable();
    private List<Document> current = new ArrayList<>();

    public DocumentsPanel(AppService svc, User user, DocType type) {
        super(new BorderLayout(0, 12));
        this.svc = svc;
        this.user = user;
        this.type = type;
        boolean rc = type == DocType.RECEIPT;
        setBackground(Ui.BG);
        setBorder(new EmptyBorder(18, 22, 18, 22));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Ui.title(Ui.t(rc ? "nav.receiving" : "nav.supply")), BorderLayout.LINE_START);
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.TRAILING, 8, 0));
        tools.setOpaque(false);
        JTextField search = Ui.field(14);
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { table.filter(search.getText()); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { table.filter(search.getText()); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { table.filter(search.getText()); }
        });
        tools.add(new JLabel(Ui.t("lbl.search") + ":"));
        tools.add(search);
        if (Perm.canPost(user.role)) {
            JButton n = Ui.success("+ " + Ui.t(rc ? "btn.newReceipt" : "btn.newIssue"));
            n.addActionListener(e -> newDocument());
            tools.add(n);
        }
        JButton view = Ui.primary(Ui.t("btn.view"));
        view.addActionListener(e -> {
            Document d = selected();
            if (d == null) Ui.info(this, Ui.t("msg.select")); else showDocument(d);
        });
        tools.add(view);
        if (Perm.canCancel(user.role)) {
            JButton c = Ui.danger(Ui.t("btn.cancelDoc"));
            c.addActionListener(e -> cancel());
            tools.add(c);
        }
        JButton ref = Ui.secondary(Ui.t("btn.refresh"));
        ref.addActionListener(e -> refresh());
        tools.add(ref);
        head.add(tools, BorderLayout.LINE_END);
        add(head, BorderLayout.PAGE_START);

        JPanel body = Ui.card();
        body.setBorder(new EmptyBorder(8, 8, 8, 8));
        body.add(Ui.scroll(table), BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && selected() != null) showDocument(selected());
            }
        });
        refresh();
    }

    private Document selected() {
        int i = table.selectedDataRow();
        return i < 0 || i >= current.size() ? null : current.get(i);
    }

    @Override
    public void refresh() {
        boolean ar = I18n.isAr();
        current = svc.documents(type);
        Table t = new Table(Ui.t("col.number"), Ui.t("col.date"), Ui.t(type == DocType.RECEIPT ? "col.supplier" : "col.customer"),
                Ui.t("col.warehouse"), Ui.t("lbl.reference"), Ui.t("col.items"), Ui.t("col.total"), Ui.t("col.status"));
        for (Document d : current) {
            Warehouse w = svc.warehouse(d.warehouseId);
            t.add(d.number, d.date.toString(), svc.partyName(d, ar), w == null ? "-" : w.name(ar), d.reference, d.lines.size(),
                    d.total(), Ui.t("doc." + d.status));
        }
        table.setData(t);
    }

    private void cancel() {
        Document d = selected();
        if (d == null) { Ui.info(this, Ui.t("msg.select")); return; }
        if (!Ui.confirm(this, Ui.t("msg.confirmCancel") + " " + d.number + "?")) return;
        try {
            svc.cancelDocument(user, d.id);
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    // ------------------------------------------------------------------ view
    private void showDocument(Document d) {
        boolean ar = I18n.isAr();
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dlg = new JDialog(owner, d.number, Dialog.ModalityType.APPLICATION_MODAL);
        JPanel info = new JPanel(new GridLayout(0, 2, 24, 8));
        info.setBackground(Color.WHITE);
        info.setBorder(new EmptyBorder(18, 22, 8, 22));
        Warehouse w = svc.warehouse(d.warehouseId);
        User u = svc.user(d.userId);
        addInfo(info, Ui.t("col.number"), d.number);
        addInfo(info, Ui.t("col.status"), Ui.t("doc." + d.status));
        addInfo(info, Ui.t("col.date"), d.date.toString());
        addInfo(info, Ui.t(type == DocType.RECEIPT ? "col.supplier" : "col.customer"), svc.partyName(d, ar));
        addInfo(info, Ui.t("col.warehouse"), w == null ? "-" : w.name(ar));
        addInfo(info, Ui.t("lbl.reference"), d.reference.isEmpty() ? "-" : d.reference);
        addInfo(info, Ui.t("col.user"), u == null ? "-" : u.fullName);
        addInfo(info, Ui.t("lbl.notes"), d.notes.isEmpty() ? "-" : d.notes);

        DataTable lines = new DataTable();
        Table t = new Table("#", Ui.t("col.code"), Ui.t("col.product"), Ui.t("col.unit"), Ui.t("col.qty"), Ui.t("col.price"), Ui.t("col.total"));
        int i = 1;
        for (Line l : d.lines) {
            Product p = svc.product(l.productId);
            t.add(i++, p == null ? "-" : p.code, p == null ? "-" : p.name(ar), p == null ? "-" : Ui.t("unit." + p.unit), l.qty, l.unitPrice, l.total());
        }
        lines.setData(t);
        JScrollPane sp = Ui.scroll(lines);
        sp.setPreferredSize(new Dimension(760, 230));
        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.setBackground(Color.WHITE);
        center.setBorder(new EmptyBorder(0, 22, 0, 22));
        center.add(sp, BorderLayout.CENTER);
        JLabel total = Ui.title(Ui.t("col.total") + ": " + Ui.money(d.total()));
        total.setFont(Ui.font(Font.BOLD, 16f));
        center.add(total, BorderLayout.PAGE_END);

        JButton print = Ui.primary(Ui.t("btn.print"));
        print.addActionListener(e -> printVoucher(d, dlg));
        JButton close = Ui.secondary(Ui.t("btn.close"));
        close.addActionListener(e -> dlg.dispose());
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.TRAILING, 10, 10));
        btns.setBackground(Color.WHITE);
        btns.add(close);
        btns.add(print);
        dlg.getContentPane().setLayout(new BorderLayout(0, 8));
        dlg.getContentPane().add(info, BorderLayout.PAGE_START);
        dlg.getContentPane().add(center, BorderLayout.CENTER);
        dlg.getContentPane().add(btns, BorderLayout.PAGE_END);
        Ui.orient(dlg.getContentPane());
        dlg.pack();
        dlg.setLocationRelativeTo(owner);
        dlg.setVisible(true);
    }

    private static void addInfo(JPanel p, String k, String v) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.add(Ui.muted(k + ":"), BorderLayout.LINE_START);
        row.add(Ui.bold(v), BorderLayout.CENTER);
        p.add(row);
    }

    void printVoucher(Document d, Component parent) {
        try {
            File dir = svc.dataDir().resolve("exports").toFile();
            Files.createDirectories(dir.toPath());
            File f = new File(dir, d.number + ".html");
            Files.write(f.toPath(), Printer.voucher(svc, d, I18n.isAr()).getBytes(StandardCharsets.UTF_8));
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) Desktop.getDesktop().browse(f.toURI());
            else Ui.info(parent, f.getAbsolutePath());
        } catch (Exception ex) {
            Ui.error(parent, ex);
        }
    }

    // ------------------------------------------------------------------ create
    private void newDocument() {
        boolean ar = I18n.isAr();
        boolean rc = type == DocType.RECEIPT;
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dlg = new JDialog(owner, Ui.t(rc ? "btn.newReceipt" : "btn.newIssue"), Dialog.ModalityType.APPLICATION_MODAL);

        JTextField date = Ui.field(10);
        date.setText(LocalDate.now().toString());
        JComboBox<CrudPanel.Choice> party = new JComboBox<>();
        if (rc) for (Supplier s : svc.suppliers()) { if (s.active) party.addItem(new CrudPanel.Choice(String.valueOf(s.id), s.name)); }
        else for (Customer c : svc.customers()) { if (c.active) party.addItem(new CrudPanel.Choice(String.valueOf(c.id), c.name)); }
        JComboBox<CrudPanel.Choice> wh = new JComboBox<>();
        for (Warehouse w : svc.warehouses()) if (w.active) wh.addItem(new CrudPanel.Choice(String.valueOf(w.id), w.name(ar)));
        JTextField ref = Ui.field(14);
        JTextField notes = Ui.field(14);

        JPanel top = new JPanel(new GridBagLayout());
        top.setBackground(Color.WHITE);
        top.setBorder(new EmptyBorder(16, 20, 6, 20));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 6, 5, 6);
        g.anchor = GridBagConstraints.LINE_START;
        Object[][] rows = {{"col.date", date, "col.warehouse", wh}, {rc ? "col.supplier" : "col.customer", party, "lbl.reference", ref}, {"lbl.notes", notes, null, null}};
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < 2; c++) {
                if (rows[r][c * 2] == null) continue;
                g.gridy = r;
                g.gridx = c * 2;
                g.weightx = 0;
                g.fill = GridBagConstraints.NONE;
                top.add(Ui.bold(Ui.t((String) rows[r][c * 2]) + ":"), g);
                g.gridx = c * 2 + 1;
                g.weightx = 1;
                g.fill = GridBagConstraints.HORIZONTAL;
                top.add((JComponent) rows[r][c * 2 + 1], g);
            }
        }

        // line entry
        JComboBox<CrudPanel.Choice> prod = new JComboBox<>();
        List<Product> products = new ArrayList<>();
        for (Product p : svc.products()) {
            if (!p.active) continue;
            products.add(p);
            prod.addItem(new CrudPanel.Choice(String.valueOf(p.id), p.code + " — " + p.name(ar)));
        }
        JTextField qty = Ui.field(6);
        JTextField price = Ui.field(8);
        JLabel avail = Ui.muted("");
        Runnable onChange = () -> {
            int i = prod.getSelectedIndex();
            if (i < 0) return;
            Product p = products.get(i);
            price.setText(String.valueOf(p.price));
            CrudPanel.Choice w = (CrudPanel.Choice) wh.getSelectedItem();
            double have = w == null ? 0 : svc.stockOf(Long.parseLong(w.key), p.id);
            avail.setText(Ui.t("lbl.available") + ": " + Ui.num(have) + " " + Ui.t("unit." + p.unit));
        };
        prod.addActionListener(e -> onChange.run());
        wh.addActionListener(e -> onChange.run());
        onChange.run();

        List<Line> lines = new ArrayList<>();
        DataTable lt = new DataTable();
        JLabel total = Ui.title("");
        total.setFont(Ui.font(Font.BOLD, 16f));
        Runnable redraw = () -> {
            Table t = new Table("#", Ui.t("col.code"), Ui.t("col.product"), Ui.t("col.qty"), Ui.t("col.price"), Ui.t("col.total"));
            double sum = 0;
            int i = 1;
            for (Line l : lines) {
                Product p = svc.product(l.productId);
                t.add(i++, p.code, p.name(ar), l.qty, l.unitPrice, l.total());
                sum += l.total();
            }
            lt.setData(t);
            total.setText(Ui.t("col.total") + ": " + Ui.money(sum));
        };
        redraw.run();

        JButton addLine = Ui.primary("+ " + Ui.t("btn.addLine"));
        addLine.addActionListener(e -> {
            try {
                int i = prod.getSelectedIndex();
                if (i < 0) throw new AppException("err.product");
                double q = Ui.parse(qty.getText());
                double pr = Ui.parse(price.getText());
                if (q <= 0) throw new AppException("err.qty");
                if (pr < 0) throw new AppException("err.negative");
                lines.add(new Line(products.get(i).id, q, pr));
                qty.setText("");
                redraw.run();
                qty.requestFocusInWindow();
            } catch (RuntimeException ex) {
                Ui.error(dlg, ex);
            }
        });
        JButton rem = Ui.danger(Ui.t("btn.removeLine"));
        rem.addActionListener(e -> {
            int i = lt.selectedDataRow();
            if (i >= 0 && i < lines.size()) { lines.remove(i); redraw.run(); }
        });

        JPanel entry = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 4));
        entry.setBackground(Color.WHITE);
        prod.setPreferredSize(new Dimension(300, 34));
        entry.add(Ui.bold(Ui.t("col.product") + ":"));
        entry.add(prod);
        entry.add(Ui.bold(Ui.t("col.qty") + ":"));
        entry.add(qty);
        entry.add(Ui.bold(Ui.t("col.price") + ":"));
        entry.add(price);
        entry.add(addLine);
        JPanel entryBox = new JPanel(new BorderLayout());
        entryBox.setBackground(Color.WHITE);
        entryBox.add(entry, BorderLayout.PAGE_START);
        JPanel availRow = new JPanel(new FlowLayout(FlowLayout.LEADING, 14, 0));
        availRow.setBackground(Color.WHITE);
        if (!rc) availRow.add(avail);
        availRow.add(rem);
        entryBox.add(availRow, BorderLayout.PAGE_END);

        JScrollPane sp = Ui.scroll(lt);
        sp.setPreferredSize(new Dimension(860, 220));
        JPanel mid = new JPanel(new BorderLayout(0, 6));
        mid.setBackground(Color.WHITE);
        mid.setBorder(new EmptyBorder(0, 20, 0, 20));
        mid.add(entryBox, BorderLayout.PAGE_START);
        mid.add(sp, BorderLayout.CENTER);

        JButton save = Ui.success(Ui.t("btn.saveNote"));
        JButton cancel = Ui.secondary(Ui.t("btn.cancel"));
        cancel.addActionListener(e -> dlg.dispose());
        save.addActionListener(e -> {
            try {
                LocalDate d;
                try {
                    d = LocalDate.parse(date.getText().trim());
                } catch (DateTimeParseException ex) {
                    throw new AppException("err.date");
                }
                CrudPanel.Choice p = (CrudPanel.Choice) party.getSelectedItem();
                CrudPanel.Choice w = (CrudPanel.Choice) wh.getSelectedItem();
                if (p == null) throw new AppException("err.party");
                if (w == null) throw new AppException("err.warehouse");
                Document doc = svc.createDocument(user, type, d, Long.parseLong(p.key), Long.parseLong(w.key), ref.getText(), notes.getText(), lines);
                dlg.dispose();
                refresh();
                if (Ui.confirm(this, Ui.t("msg.savedNote") + " " + doc.number + "\n" + Ui.t("msg.askPrint"))) printVoucher(doc, this);
            } catch (RuntimeException ex) {
                Ui.error(dlg, ex);
            }
        });
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(Color.WHITE);
        bottom.setBorder(new EmptyBorder(8, 20, 10, 20));
        bottom.add(total, BorderLayout.LINE_START);
        JPanel bb = new JPanel(new FlowLayout(FlowLayout.TRAILING, 10, 0));
        bb.setOpaque(false);
        bb.add(cancel);
        bb.add(save);
        bottom.add(bb, BorderLayout.LINE_END);

        dlg.getContentPane().setLayout(new BorderLayout(0, 8));
        dlg.getContentPane().add(top, BorderLayout.PAGE_START);
        dlg.getContentPane().add(mid, BorderLayout.CENTER);
        dlg.getContentPane().add(bottom, BorderLayout.PAGE_END);
        Ui.orient(dlg.getContentPane());
        dlg.pack();
        dlg.setLocationRelativeTo(owner);
        dlg.setVisible(true);
    }
}
