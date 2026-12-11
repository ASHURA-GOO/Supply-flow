package com.supplyflow.desktop;

import com.supplyflow.core.AppException;
import com.supplyflow.core.AppService;
import com.supplyflow.core.Models.Entity;
import com.supplyflow.core.Table;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Generic list + add/edit/delete screen driven by column and field descriptions. */
public class CrudPanel<T extends Entity> extends JPanel implements Refreshable {
    public enum Type { TEXT, NUMBER, CHOICE, BOOL, PASSWORD, AREA }

    public static final class Choice {
        public final String key;
        public final String label;
        public Choice(String key, String label) { this.key = key; this.label = label; }
        @Override public String toString() { return label; }
    }

    public static final class Column<T> {
        final String header;
        final Function<T, Object> value;
        public Column(String header, Function<T, Object> value) { this.header = header; this.value = value; }
    }

    public static final class Field<T> {
        final String label;
        final Type type;
        final Function<T, String> get;
        final BiConsumer<T, String> set;
        Supplier<List<Choice>> choices;
        boolean required;

        public Field(String label, Type type, Function<T, String> get, BiConsumer<T, String> set) {
            this.label = label;
            this.type = type;
            this.get = get;
            this.set = set;
        }

        public Field<T> required() { this.required = true; return this; }
        public Field<T> choices(Supplier<List<Choice>> c) { this.choices = c; return this; }
    }

    private final String titleText;
    private final Supplier<List<T>> loader;
    private final List<Column<T>> columns;
    private final List<Field<T>> fields;
    private final Supplier<T> factory;
    private final Consumer<T> saver;
    private final Consumer<Long> deleter;
    private final boolean canEdit;
    private final DataTable table = new DataTable();
    private List<T> current = new ArrayList<>();

    public CrudPanel(String titleText, Supplier<List<T>> loader, List<Column<T>> columns, List<Field<T>> fields,
                     Supplier<T> factory, Consumer<T> saver, Consumer<Long> deleter, boolean canEdit) {
        super(new BorderLayout(0, 12));
        this.titleText = titleText;
        this.loader = loader;
        this.columns = columns;
        this.fields = fields;
        this.factory = factory;
        this.saver = saver;
        this.deleter = deleter;
        this.canEdit = canEdit;
        setBackground(Ui.BG);
        setBorder(new EmptyBorder(18, 22, 18, 22));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Ui.title(titleText), BorderLayout.LINE_START);

        JPanel tools = new JPanel(new FlowLayout(FlowLayout.TRAILING, 8, 0));
        tools.setOpaque(false);
        JTextField search = Ui.field(14);
        search.putClientProperty("JTextField.placeholderText", Ui.t("lbl.search"));
        search.setToolTipText(Ui.t("lbl.search"));
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { table.filter(search.getText()); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { table.filter(search.getText()); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { table.filter(search.getText()); }
        });
        tools.add(new JLabel(Ui.t("lbl.search") + ":"));
        tools.add(search);
        if (canEdit) {
            JButton add = Ui.primary("+ " + Ui.t("btn.add"));
            add.addActionListener(e -> openForm(null));
            JButton edit = Ui.secondary(Ui.t("btn.edit"));
            edit.addActionListener(e -> {
                T s = selected();
                if (s != null) openForm(s); else Ui.info(this, Ui.t("msg.select"));
            });
            JButton del = Ui.danger(Ui.t("btn.delete"));
            del.addActionListener(e -> delete());
            tools.add(add);
            tools.add(edit);
            tools.add(del);
        }
        JButton exp = Ui.secondary(Ui.t("btn.export"));
        exp.addActionListener(e -> table.exportCsv(this, titleText));
        JButton ref = Ui.secondary(Ui.t("btn.refresh"));
        ref.addActionListener(e -> refresh());
        tools.add(exp);
        tools.add(ref);
        head.add(tools, BorderLayout.LINE_END);
        add(head, BorderLayout.PAGE_START);

        JPanel body = Ui.card();
        body.setBorder(new EmptyBorder(8, 8, 8, 8));
        body.add(Ui.scroll(table), BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);
        if (canEdit) {
            table.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    if (e.getClickCount() == 2 && selected() != null) openForm(selected());
                }
            });
        }
        refresh();
    }

    private T selected() {
        int i = table.selectedDataRow();
        return i < 0 || i >= current.size() ? null : current.get(i);
    }

    @Override
    public void refresh() {
        current = new ArrayList<>(loader.get());
        List<String> heads = new ArrayList<>();
        for (Column<T> c : columns) heads.add(c.header);
        Table t = new Table(heads.toArray(new String[0]));
        for (T e : current) {
            Object[] cells = new Object[columns.size()];
            for (int i = 0; i < cells.length; i++) cells[i] = columns.get(i).value.apply(e);
            t.add(cells);
        }
        table.setData(t);
    }

    private void delete() {
        T s = selected();
        if (s == null) { Ui.info(this, Ui.t("msg.select")); return; }
        if (!Ui.confirm(this, Ui.t("msg.confirmDelete"))) return;
        try {
            deleter.accept(s.id);
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private void openForm(T existing) {
        T work = existing == null ? factory.get() : AppService.copy(existing);
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dlg = new JDialog(owner, titleText + " — " + Ui.t(existing == null ? "btn.add" : "btn.edit"), Dialog.ModalityType.APPLICATION_MODAL);
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(new EmptyBorder(20, 24, 10, 24));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 4, 6, 4);
        g.anchor = GridBagConstraints.LINE_START;
        List<JComponent> inputs = new ArrayList<>();
        int row = 0;
        for (Field<T> f : fields) {
            g.gridy = row++;
            g.gridx = 0;
            g.weightx = 0;
            g.fill = GridBagConstraints.NONE;
            form.add(Ui.bold(Ui.t(f.label) + (f.required ? " *" : "")), g);
            JComponent in;
            String val = f.get.apply(work);
            switch (f.type) {
                case CHOICE: {
                    JComboBox<Choice> cb = new JComboBox<>();
                    Choice sel = null;
                    for (Choice c : f.choices.get()) {
                        cb.addItem(c);
                        if (c.key.equals(val)) sel = c;
                    }
                    if (sel != null) cb.setSelectedItem(sel);
                    cb.setPreferredSize(new Dimension(280, 34));
                    in = cb;
                    break;
                }
                case BOOL: {
                    JCheckBox ck = new JCheckBox();
                    ck.setSelected("true".equals(val));
                    ck.setOpaque(false);
                    in = ck;
                    break;
                }
                case PASSWORD: {
                    JPasswordField pf = new JPasswordField(22);
                    pf.setPreferredSize(new Dimension(280, 34));
                    in = pf;
                    break;
                }
                case AREA: {
                    JTextArea ta = new JTextArea(val == null ? "" : val, 3, 22);
                    ta.setLineWrap(true);
                    ta.setWrapStyleWord(true);
                    in = new JScrollPane(ta);
                    in.setPreferredSize(new Dimension(280, 70));
                    break;
                }
                default: {
                    JTextField tf = Ui.field(22);
                    tf.setText(val == null ? "" : val);
                    tf.setPreferredSize(new Dimension(280, 34));
                    in = tf;
                }
            }
            inputs.add(in);
            g.gridx = 1;
            g.weightx = 1;
            g.fill = GridBagConstraints.HORIZONTAL;
            form.add(in, g);
        }
        JButton ok = Ui.primary(Ui.t("btn.save"));
        JButton cancel = Ui.secondary(Ui.t("btn.cancel"));
        cancel.addActionListener(e -> dlg.dispose());
        ok.addActionListener(e -> {
            try {
                for (int i = 0; i < fields.size(); i++) {
                    Field<T> f = fields.get(i);
                    JComponent in = inputs.get(i);
                    String v;
                    if (in instanceof JComboBox) {
                        Object s = ((JComboBox<?>) in).getSelectedItem();
                        v = s == null ? "" : ((Choice) s).key;
                    } else if (in instanceof JCheckBox) v = String.valueOf(((JCheckBox) in).isSelected());
                    else if (in instanceof JPasswordField) v = new String(((JPasswordField) in).getPassword());
                    else if (in instanceof JScrollPane) v = ((JTextArea) ((JScrollPane) in).getViewport().getView()).getText();
                    else v = ((JTextField) in).getText();
                    if (f.required && v.trim().isEmpty()) throw new AppException("err.required");
                    f.set.accept(work, v);
                }
                saver.accept(work);
                dlg.dispose();
                refresh();
            } catch (RuntimeException ex) {
                Ui.error(dlg, ex);
            }
        });
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.TRAILING, 10, 10));
        btns.setBackground(Color.WHITE);
        btns.add(cancel);
        btns.add(ok);
        dlg.getContentPane().setLayout(new BorderLayout());
        dlg.getContentPane().add(form, BorderLayout.CENTER);
        dlg.getContentPane().add(btns, BorderLayout.PAGE_END);
        Ui.orient(dlg.getContentPane());
        dlg.getRootPane().setDefaultButton(ok);
        dlg.pack();
        dlg.setMinimumSize(new Dimension(460, dlg.getHeight()));
        dlg.setLocationRelativeTo(owner);
        dlg.setVisible(true);
    }
}
