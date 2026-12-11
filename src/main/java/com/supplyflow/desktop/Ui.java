package com.supplyflow.desktop;

import com.supplyflow.core.AppException;
import com.supplyflow.core.I18n;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.plaf.basic.BasicButtonUI;

/** Look & feel helpers shared by all desktop screens. */
public final class Ui {
    public static final Color NAVY = new Color(0x16213E);
    public static final Color NAVY2 = new Color(0x1F2937);
    public static final Color PRIMARY = new Color(0x1E6BB8);
    public static final Color ACCENT = new Color(0x0EA5E9);
    public static final Color BG = new Color(0xF8FAFC);
    public static final Color CARD = Color.WHITE;
    public static final Color TEXT = new Color(0x1E293B);
    public static final Color MUTED = new Color(0x6B7280);
    public static final Color BORDER = new Color(0xE5E7EB);
    public static final Color OK = new Color(0x16A34A);
    public static final Color WARN = new Color(0xD97706);
    public static final Color DANGER = new Color(0xDC2626);
    public static final Color ZEBRA = new Color(0xF8FAFC);

    private static String family;
    public static float FONT_SCALE = 1.0f;
    public static boolean SIDEBAR_COMPACT = false;

    private Ui() {}

    public static String t(String key) { return I18n.t(key); }

    public static synchronized Font font(int style, float size) {
        if (family == null) {
            family = "SansSerif";
            java.util.Set<String> have = new java.util.HashSet<>(java.util.Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
            for (String f : new String[]{"Segoe UI", "Tahoma", "Noto Sans", "Arial", "DejaVu Sans"}) {
                if (have.contains(f)) { family = f; break; }
            }
        }
        return new Font(family, style, 1).deriveFont(style, size * FONT_SCALE);
    }

    public static void installLookAndFeel() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) { UIManager.setLookAndFeel(info.getClassName()); break; }
            }
        } catch (Exception ignored) { }
        UIManager.put("defaultFont", font(Font.PLAIN, 13f));
        UIManager.put("nimbusSelectionBackground", PRIMARY);
        UIManager.put("nimbusFocus", PRIMARY);
        UIManager.put("Table.selectionBackground", new Color(0xDBEAFE));
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("ToolTip.font", font(Font.PLAIN, 12f));
        applyDialogTexts();
    }

    public static void applyDialogTexts() {
        UIManager.put("OptionPane.yesButtonText", t("btn.yes"));
        UIManager.put("OptionPane.noButtonText", t("btn.no"));
        UIManager.put("OptionPane.okButtonText", t("btn.ok"));
        UIManager.put("OptionPane.cancelButtonText", t("btn.cancel"));
    }

    // ------------------------------------------------------------ formatting
    private static final DecimalFormat NUM = new DecimalFormat("#,##0.###", DecimalFormatSymbols.getInstance(Locale.US));
    private static final DecimalFormat MONEY = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));

    public static String num(double v) { synchronized (NUM) { return NUM.format(v); } }
    public static String money(double v) { synchronized (MONEY) { return MONEY.format(v); } }

    public static double parse(String s) {
        try {
            String x = s == null ? "" : s.trim().replace(',', '.');
            return x.isEmpty() ? 0 : Double.parseDouble(x);
        } catch (NumberFormatException e) {
            throw new AppException("err.number", s);
        }
    }

    public static String yn(boolean b) { return b ? "✔" : "✘"; }

    // ------------------------------------------------------------ components
    public static class RButton extends JButton {
        private final Color base;

        public RButton(String text, Color base) {
            super(text);
            this.base = base;
            init();
        }

        private void init() {
            setUI(new BasicButtonUI());
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setForeground(base.equals(CARD) || base.equals(BG) ? TEXT : Color.WHITE);
            setFont(font(Font.BOLD, 13f));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(8, 18, 8, 18));
        }

        @Override
        public void updateUI() {
            super.updateUI();
            if (base != null) init();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color c = base;
            if (!isEnabled()) c = new Color(0xCBD5E1);
            else if (getModel().isPressed()) c = base.darker();
            else if (getModel().isRollover()) c = base.brighter();
            g2.setColor(c);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 12, 12));
            if (base.equals(CARD) || base.equals(BG)) {
                g2.setColor(BORDER);
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 12, 12));
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static JButton button(String text, Color color) { return new RButton(text, color); }
    public static JButton primary(String text) { return new RButton(text, PRIMARY); }
    public static JButton secondary(String text) { return new RButton(text, BG); }
    public static JButton danger(String text) { return new RButton(text, DANGER); }
    public static JButton success(String text) { return new RButton(text, OK); }

    public static JLabel title(String text) {
        JLabel l = new JLabel(text);
        l.setFont(font(Font.BOLD, 22f));
        l.setForeground(TEXT);
        return l;
    }

    public static JLabel muted(String text) {
        JLabel l = new JLabel(text);
        l.setFont(font(Font.PLAIN, 13f));
        l.setForeground(MUTED);
        return l;
    }

    public static JLabel bold(String text) {
        JLabel l = new JLabel(text);
        l.setFont(font(Font.BOLD, 13f));
        l.setForeground(TEXT);
        return l;
    }

    public static JPanel card() {
        JPanel p = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(CARD);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 16, 16));
                g2.setColor(BORDER);
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 16, 16));
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(14, 16, 14, 16));
        return p;
    }

    public static JTextField field(int cols) {
        JTextField f = new JTextField(cols);
        f.setFont(font(Font.PLAIN, 14f));
        f.setBorder(BorderFactory.createCompoundBorder(new LineBorder(BORDER, 1, true), new EmptyBorder(6, 8, 6, 8)));
        return f;
    }

    public static JScrollPane scroll(Component c) {
        JScrollPane sp = new JScrollPane(c);
        sp.setBorder(new LineBorder(BORDER, 1, true));
        sp.getViewport().setBackground(CARD);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        return sp;
    }

    public static JPanel page(String title, JComponent right) {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setBackground(BG);
        p.setBorder(new EmptyBorder(18, 22, 18, 22));
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(title(title), BorderLayout.LINE_START);
        if (right != null) head.add(right, BorderLayout.LINE_END);
        p.add(head, BorderLayout.PAGE_START);
        return p;
    }

    // ------------------------------------------------------------ messages
    public static void error(Component parent, Throwable e) {
        String msg;
        if (e instanceof AppException) msg = ((AppException) e).message(I18n.isAr());
        else msg = t("err.unexpected") + "\n" + e.getMessage();
        JOptionPane.showMessageDialog(parent, msg, t("app.name"), JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, t("app.name"), JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirm(Component parent, String msg) {
        return JOptionPane.showConfirmDialog(parent, msg, t("app.name"), JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    public static void orient(Component c) {
        c.applyComponentOrientation(I18n.isAr() ? ComponentOrientation.RIGHT_TO_LEFT : ComponentOrientation.LEFT_TO_RIGHT);
    }

    // ------------------------------------------------------------ logo
    public static void drawLogo(Graphics2D g, int x, int y, int size, Color box, Color arrow) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(box);
        g.fill(new RoundRectangle2D.Float(x, y, size, size, size * 0.28f, size * 0.28f));
        g.setColor(arrow);
        float s = size / 100f;
        g.setStroke(new BasicStroke(6f * s, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        // cube
        int[] cx = {(int) (x + 50 * s), (int) (x + 76 * s), (int) (x + 76 * s), (int) (x + 50 * s), (int) (x + 24 * s), (int) (x + 24 * s)};
        int[] cy = {(int) (y + 20 * s), (int) (y + 35 * s), (int) (y + 65 * s), (int) (y + 80 * s), (int) (y + 65 * s), (int) (y + 35 * s)};
        g.drawPolygon(cx, cy, 6);
        g.drawLine((int) (x + 24 * s), (int) (y + 35 * s), (int) (x + 50 * s), (int) (y + 50 * s));
        g.drawLine((int) (x + 76 * s), (int) (y + 35 * s), (int) (x + 50 * s), (int) (y + 50 * s));
        g.drawLine((int) (x + 50 * s), (int) (y + 50 * s), (int) (x + 50 * s), (int) (y + 80 * s));
        g.setStroke(new BasicStroke(1f));
    }

    public static Image appIcon(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        drawLogo(g, 0, 0, size, PRIMARY, Color.WHITE);
        g.dispose();
        return img;
    }

    public static void dot(Graphics2D g, int x, int y, int d, Color c) {
        g.setColor(c);
        g.fill(new Ellipse2D.Float(x, y, d, d));
    }
}
