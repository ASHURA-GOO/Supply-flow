package com.supplyflow.desktop;

import com.supplyflow.core.I18n;
import com.supplyflow.core.Table;
import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.*;

/** Read-only, sortable, filterable, zebra-striped table that displays a {@link Table}. */
public class DataTable extends JTable {
    private final DefaultTableModel model = new DefaultTableModel() {
        @Override
        public boolean isCellEditable(int r, int c) { return false; }

        @Override
        public Class<?> getColumnClass(int c) {
            for (int r = 0; r < getRowCount(); r++) {
                Object v = getValueAt(r, c);
                if (v != null) return v.getClass();
            }
            return String.class;
        }
    };
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
    private Table data = new Table();

    public DataTable() {
        super();
        setModel(model);
        setRowSorter(sorter);
        setRowHeight(34);
        setShowVerticalLines(false);
        setShowHorizontalLines(true);
        setGridColor(Ui.BORDER);
        setIntercellSpacing(new Dimension(0, 1));
        setFont(Ui.font(Font.PLAIN, 13f));
        setFillsViewportHeight(true);
        setAutoResizeMode(AUTO_RESIZE_ALL_COLUMNS);
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        getTableHeader().setReorderingAllowed(false);
        getTableHeader().setPreferredSize(new Dimension(100, 38));
        getTableHeader().setDefaultRenderer(new HeaderRenderer());
        setDefaultRenderer(Object.class, new CellRenderer());
        setDefaultRenderer(Number.class, new CellRenderer());
        setDefaultRenderer(String.class, new CellRenderer());
        setDefaultRenderer(Double.class, new CellRenderer());
        setDefaultRenderer(Long.class, new CellRenderer());
        setDefaultRenderer(Integer.class, new CellRenderer());
    }

    public Table data() { return data; }

    public void setData(Table t) {
        int sel = getSelectedRow();
        data = t;
        Object[][] rows = new Object[t.rows.size()][];
        for (int i = 0; i < rows.length; i++) rows[i] = t.rows.get(i).toArray();
        model.setDataVector(rows, t.headers.toArray());
        autoSize();
        if (sel >= 0 && sel < getRowCount()) setRowSelectionInterval(sel, sel);
    }

    private void autoSize() {
        TableColumnModel cm = getColumnModel();
        for (int c = 0; c < cm.getColumnCount(); c++) {
            TableColumn col = cm.getColumn(c);
            int w = getTableHeader().getDefaultRenderer().getTableCellRendererComponent(this, col.getHeaderValue(), false, false, -1, c)
                    .getPreferredSize().width;
            for (int r = 0; r < Math.min(getRowCount(), 60); r++) {
                w = Math.max(w, prepareRenderer(getCellRenderer(r, c), r, c).getPreferredSize().width);
            }
            col.setPreferredWidth(Math.min(Math.max(w + 12, 70), 320));
        }
    }

    public void filter(String text) {
        if (text == null || text.trim().isEmpty()) sorter.setRowFilter(null);
        else sorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(text.trim())));
    }

    /** Index of the selected row in the underlying data (or -1). */
    public int selectedDataRow() {
        int v = getSelectedRow();
        return v < 0 ? -1 : convertRowIndexToModel(v);
    }

    public void exportCsv(Component parent, String baseName) {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File(baseName + ".csv"));
        if (fc.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".csv")) f = new File(f.getPath() + ".csv");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
            w.write('\uFEFF');
            List<String> hs = new ArrayList<>(data.headers);
            w.write(csvLine(new ArrayList<Object>(hs)));
            for (int r = 0; r < getRowCount(); r++) {
                List<Object> row = new ArrayList<>();
                int mr = convertRowIndexToModel(r);
                for (int c = 0; c < model.getColumnCount(); c++) row.add(model.getValueAt(mr, c));
                w.write(csvLine(row));
            }
            Ui.info(parent, I18n.t("msg.exported") + "\n" + f.getAbsolutePath());
        } catch (IOException e) {
            Ui.error(parent, e);
        }
    }

    private static String csvLine(List<Object> cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(',');
            String s = cells.get(i) == null ? "" : cells.get(i).toString();
            if (s.contains(",") || s.contains("\"") || s.contains("\n")) s = "\"" + s.replace("\"", "\"\"") + "\"";
            sb.append(s);
        }
        return sb.append("\r\n").toString();
    }

    // ------------------------------------------------------------ renderers
    private static final class HeaderRenderer extends DefaultTableCellRenderer {
        HeaderRenderer() {
            setHorizontalAlignment(SwingConstants.LEADING);
            setOpaque(true);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            super.getTableCellRendererComponent(t, v, false, false, r, c);
            setBackground(new Color(0xE8EEF7));
            setForeground(Ui.NAVY);
            setFont(Ui.font(Font.BOLD, 12.5f));
            setBorder(new EmptyBorder(0, 10, 0, 10));
            return this;
        }
    }

    private static final class CellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            String text;
            boolean number = v instanceof Number;
            if (v instanceof Double || v instanceof Float) text = Ui.num(((Number) v).doubleValue());
            else if (v == null) text = "";
            else if (number) text = v.toString();
            else text = v.toString();
            super.getTableCellRendererComponent(t, text, sel, foc, r, c);
            setHorizontalAlignment(number ? SwingConstants.CENTER : SwingConstants.LEADING);
            setBorder(new EmptyBorder(0, 10, 0, 10));
            setFont(Ui.font(Font.PLAIN, 13f));
            if (!sel) setBackground(r % 2 == 0 ? Color.WHITE : Ui.ZEBRA);
            setForeground(Ui.TEXT);
            if (!number && v != null) {
                String s = v.toString();
                if (s.equals(I18n.t("st.out")) || s.equals(I18n.t("doc.CANCELLED"))) setForeground(Ui.DANGER);
                else if (s.equals(I18n.t("st.low"))) setForeground(Ui.WARN);
                else if (s.equals(I18n.t("st.ok")) || s.equals(I18n.t("doc.POSTED"))) setForeground(Ui.OK);
            } else if (number && ((Number) v).doubleValue() < 0) {
                setForeground(Ui.DANGER);
            }
            return this;
        }
    }
}
