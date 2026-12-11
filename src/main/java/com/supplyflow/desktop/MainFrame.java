package com.supplyflow.desktop;

import com.supplyflow.core.*;
import com.supplyflow.core.Models.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Main window: dark sidebar, header bar and a card area with all screens (lazily created). */
public class MainFrame extends JFrame {
    private final AppService svc;
    private final User user;
    private final List<String> mobileUrls;
    private final Runnable onLogout;
    private final CardLayout cards = new CardLayout();
    private final JPanel center = new JPanel(cards);
    private final Map<String, Refreshable> screens = new LinkedHashMap<>();
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();
    private final Map<String, java.util.function.Supplier<JComponent>> factories = new LinkedHashMap<>();
    private String active = "dashboard";
    private boolean sidebarCompact = Ui.SIDEBAR_COMPACT;
    private long seenVersion;
    private Timer poll;

    public MainFrame(AppService svc, User user, List<String> mobileUrls, Runnable onLogout) {
        this.svc = svc;
        this.user = user;
        this.mobileUrls = mobileUrls;
        this.onLogout = onLogout;
        setIconImage(Ui.appIcon(64));
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        build();
        setSize(1320, 820);
        setMinimumSize(new Dimension(1050, 680));
        setLocationRelativeTo(null);
        poll = new Timer(3000, e -> {
            long v = svc.version();
            if (v != seenVersion) {
                seenVersion = v;
                Refreshable r = screens.get(active);
                if (r != null && !(r instanceof AboutPanel)) r.refresh();
            }
        });
        poll.start();
    }

    private void build() {
        seenVersion = svc.version();
        setTitle(Ui.t("app.name") + " — " + Ui.t("app.fullname"));
        Role r = user.role;
        boolean edit = Perm.canEditMaster(r);

        factories.clear();
        factories.put("dashboard", () -> new DashboardPanel(svc, user));
        factories.put("receiving", () -> new DocumentsPanel(svc, user, DocType.RECEIPT));
        factories.put("supply", () -> new DocumentsPanel(svc, user, DocType.ISSUE));
        factories.put("stock", () -> new ReportsPanel(svc, ReportsPanel.Mode.STOCK));
        factories.put("products", () -> products(edit));
        factories.put("categories", () -> categories(edit));
        factories.put("suppliers", () -> suppliers(edit));
        factories.put("customers", () -> customers(edit));
        factories.put("warehouses", () -> warehouses(edit));
        factories.put("reports", () -> new ReportsPanel(svc, ReportsPanel.Mode.REPORTS));
        if (Perm.canManageUsers(r)) factories.put("users", this::users);
        if (Perm.canViewAudit(r)) factories.put("audit", () -> new ReportsPanel(svc, ReportsPanel.Mode.AUDIT));
        factories.put("about", () -> new AboutPanel(svc, user, mobileUrls));

        // ---- sidebar (logo toggles the full navbar)
        final int COLLAPSED_W = 64;
        final int EXPANDED_W = 250;
        sidebarCompact = true;

        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBackground(Ui.NAVY);
        side.setBorder(new EmptyBorder(14, 10, 14, 10));
        side.setPreferredSize(new Dimension(COLLAPSED_W, 100));
        side.setMinimumSize(new Dimension(COLLAPSED_W, 100));

        // Brand row: logo button (alone when collapsed) + name outside the logo box (when expanded).
        // The logo itself is the toggle: show/hide the menu.
        JLabel bn = new JLabel(Ui.t("app.name"));
        bn.setFont(Ui.font(Font.BOLD, 17f));
        bn.setForeground(Color.WHITE);
        JLabel bs = new JLabel(Ui.t("app.tagline"));
        bs.setFont(Ui.font(Font.PLAIN, 10.5f));
        bs.setForeground(new Color(0x9AA8C2));

        JButton logoBtn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Ui.drawLogo(g2, 0, 0, Math.min(getWidth() - 1, getHeight() - 1), Ui.PRIMARY, Color.WHITE);
                g2.dispose();
            }
        };
        logoBtn.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        logoBtn.setContentAreaFilled(false);
        logoBtn.setBorderPainted(false);
        logoBtn.setFocusPainted(false);
        logoBtn.setOpaque(false);
        logoBtn.setForeground(Color.WHITE);
        logoBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logoBtn.setToolTipText(I18n.isAr() ? "إظهار / إخفاء القائمة" : "Show / hide menu");
        logoBtn.setPreferredSize(new Dimension(40, 40));
        logoBtn.setMinimumSize(new Dimension(40, 40));
        logoBtn.setMaximumSize(new Dimension(40, 40));
        logoBtn.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel texts = new JPanel();
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.setOpaque(false);
        texts.add(bn);
        texts.add(bs);

        JPanel brand = new JPanel(new BorderLayout(10, 0));
        brand.setOpaque(false);
        brand.add(logoBtn, BorderLayout.LINE_START);
        brand.add(texts, BorderLayout.CENTER);
        brand.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        side.add(brand);
        side.add(Box.createVerticalStrut(18));

        String[][] groups = {{"dashboard"}, {"receiving", "supply", "stock"}, {"products", "categories", "suppliers", "customers", "warehouses"},
                {"reports", "users", "audit"}, {"about"}};
        navButtons.clear();
        java.util.List<JComponent> navSpacing = new java.util.ArrayList<>();
        for (String[] grp : groups) {
            for (String id : grp) {
                if (!factories.containsKey(id)) continue;
                JButton b = nav(id);
                navButtons.put(id, b);
                b.setAlignmentX(Component.LEFT_ALIGNMENT);
                // full width inside the sidebar
                b.setPreferredSize(new Dimension(EXPANDED_W - 20, 42));
                b.setMinimumSize(new Dimension(EXPANDED_W - 20, 42));
                b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
                side.add(b);
                Component strut = Box.createVerticalStrut(4);
                navSpacing.add((JComponent) strut);
                side.add(strut);
            }
            Component sep = Box.createVerticalStrut(10);
            navSpacing.add((JComponent) sep);
            side.add(sep);
        }
        side.add(Box.createVerticalGlue());

        // Apply a sidebar state; animate = simple width tween with swing Timer.
        final java.util.function.Consumer<Boolean> applyState = expanded -> {
            boolean open = Boolean.TRUE.equals(expanded);
            bn.setVisible(open);
            bs.setVisible(open);
            texts.setVisible(open);
            for (JButton nb : navButtons.values()) {
                nb.setVisible(open);
                nb.setText(open ? nb.getActionCommand() : "");
            }
            for (JComponent s : navSpacing) s.setVisible(open);
            int target = open ? EXPANDED_W : COLLAPSED_W;
            side.setPreferredSize(new Dimension(target, 100));
            side.setMinimumSize(new Dimension(target, 100));
            revalidate();
            repaint();
        };

        // Simple dynamic (animate width over ~140ms)
        final javax.swing.Timer[] anim = new javax.swing.Timer[1];
        final java.util.function.Consumer<Boolean> toggleSidebar = expanded -> {
            if (anim[0] != null && anim[0].isRunning()) anim[0].stop();
            final int from = side.getPreferredSize().width;
            final int to = Boolean.TRUE.equals(expanded) ? EXPANDED_W : COLLAPSED_W;
            final int steps = 7;
            final int[] step = {0};
            anim[0] = new javax.swing.Timer(18, e -> {
                step[0]++;
                int w = from + (to - from) * step[0] / steps;
                side.setPreferredSize(new Dimension(w, 100));
                side.setMinimumSize(new Dimension(w, 100));
                if (step[0] >= steps) {
                    ((javax.swing.Timer) e.getSource()).stop();
                    applyState.accept(Boolean.TRUE.equals(expanded));
                } else {
                    // during animation keep expanded labels visible only when opening
                    if (Boolean.TRUE.equals(expanded)) {
                        for (JButton nb : navButtons.values()) { nb.setVisible(true); nb.setText(nb.getActionCommand()); }
                        bn.setVisible(true); bs.setVisible(true); texts.setVisible(true);
                        for (JComponent s : navSpacing) s.setVisible(true);
                    }
                    revalidate();
                    repaint();
                }
            });
            anim[0].start();
        };

        logoBtn.addActionListener(e -> {
            sidebarCompact = !sidebarCompact;
            toggleSidebar.accept(!sidebarCompact);
            Ui.SIDEBAR_COMPACT = sidebarCompact; // keep setting for next build()
        });

        // Initial state: collapsed, logo only (blue dot/button under logo hidden with the menu)
        applyState.accept(false);

        // ---- header
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Color.WHITE);
        header.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER), new EmptyBorder(10, 22, 10, 22)));
        JLabel who = new JLabel(user.fullName.split(" / ")[I18n.isAr() && user.fullName.contains(" / ") ? 1 : 0] + "  •  " + Ui.t("role." + user.role));
        who.setFont(Ui.font(Font.BOLD, 13f));
        who.setForeground(Ui.MUTED);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.TRAILING, 10, 0));
        right.setOpaque(false);
        JButton lang = Ui.secondary(I18n.isAr() ? "English" : "العربية");
        lang.addActionListener(e -> switchLanguage());
        JButton out = Ui.danger(Ui.t("btn.logout"));
        out.addActionListener(e -> {
            poll.stop();
            dispose();
            onLogout.run();
        });
        right.add(lang);
        right.add(out);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        left.setOpaque(false);
        left.add(who);
        header.add(left, BorderLayout.LINE_START);
        header.add(right, BorderLayout.LINE_END);

        center.removeAll();
        screens.clear();
        center.setBackground(Ui.BG);

        JPanel root = new JPanel(new BorderLayout());
        root.add(side, BorderLayout.LINE_START);
        JPanel main = new JPanel(new BorderLayout());
        main.add(header, BorderLayout.PAGE_START);
        main.add(center, BorderLayout.CENTER);
        root.add(main, BorderLayout.CENTER);
        setContentPane(root);
        Ui.orient(root);
        show(factories.containsKey(active) ? active : "dashboard");
    }

    private JButton nav(String id) {
        JButton b = new JButton(Ui.t("nav." + id)) {
            @Override
            protected void paintComponent(Graphics g) {
                if (!isVisible()) return;
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean sel = id.equals(active);
                if (sel) g2.setColor(Ui.PRIMARY);
                else if (getModel().isRollover()) g2.setColor(Ui.NAVY2);
                else g2.setColor(Ui.NAVY);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.dispose();
                setForeground(sel ? Color.WHITE : new Color(0xE2E8F0));
                super.paintComponent(g);
            }
        };
        b.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setFont(Ui.font(Font.BOLD, 13.5f));
        b.setHorizontalAlignment(SwingConstants.LEADING);
        b.setBorder(new EmptyBorder(10, 16, 10, 16));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setActionCommand(Ui.t("nav." + id));
        if (sidebarCompact) b.setText("");
        b.addActionListener(e -> show(id));
        return b;
    }

    private void show(String id) {
        active = id;
        if (!screens.containsKey(id)) {
            JComponent c = factories.get(id).get();
            Ui.orient(c);
            screens.put(id, (Refreshable) c);
            center.add(c, id);
        } else {
            screens.get(id).refresh();
        }
        cards.show(center, id);
        for (JButton b : navButtons.values()) b.repaint();
    }

    private void switchLanguage() {
        I18n.setArabic(!I18n.isAr());
        Ui.applyDialogTexts();
        build();
        revalidate();
        repaint();
    }

    // ------------------------------------------------------------------ master data screens
    private static String ar(Entity e) { return e instanceof Named ? ((Named) e).name(I18n.isAr()) : ""; }

    private JComponent categories(boolean edit) {
        List<CrudPanel.Column<Category>> cols = List.of(
                new CrudPanel.Column<>(Ui.t("lbl.nameAr"), c -> c.nameAr), new CrudPanel.Column<>(Ui.t("lbl.nameEn"), c -> c.nameEn));
        List<CrudPanel.Field<Category>> fields = List.of(
                new CrudPanel.Field<Category>("lbl.nameAr", CrudPanel.Type.TEXT, c -> c.nameAr, (c, v) -> c.nameAr = v),
                new CrudPanel.Field<Category>("lbl.nameEn", CrudPanel.Type.TEXT, c -> c.nameEn, (c, v) -> c.nameEn = v));
        return new CrudPanel<>(Ui.t("nav.categories"), svc::categories, cols, fields, Category::new, c -> svc.saveCategory(user, c),
                id -> svc.deleteCategory(user, id), edit);
    }

    private List<CrudPanel.Choice> unitChoices() {
        List<CrudPanel.Choice> l = new ArrayList<>();
        for (String u : AppService.UNITS) l.add(new CrudPanel.Choice(u, Ui.t("unit." + u)));
        return l;
    }

    private JComponent products(boolean edit) {
        List<CrudPanel.Column<Product>> cols = List.of(
                new CrudPanel.Column<>(Ui.t("col.code"), p -> p.code),
                new CrudPanel.Column<>(Ui.t("col.product"), p -> p.name(I18n.isAr())),
                new CrudPanel.Column<>(Ui.t("col.category"), p -> { Category c = svc.category(p.categoryId); return c == null ? "-" : c.name(I18n.isAr()); }),
                new CrudPanel.Column<>(Ui.t("col.unit"), p -> Ui.t("unit." + p.unit)),
                new CrudPanel.Column<>(Ui.t("col.min"), p -> p.minStock),
                new CrudPanel.Column<>(Ui.t("col.price"), p -> p.price),
                new CrudPanel.Column<>(Ui.t("col.qty"), p -> svc.totalStock(p.id)),
                new CrudPanel.Column<>(Ui.t("lbl.active"), p -> Ui.yn(p.active)));
        List<CrudPanel.Field<Product>> fields = List.of(
                new CrudPanel.Field<Product>("col.code", CrudPanel.Type.TEXT, p -> p.code, (p, v) -> p.code = v).required(),
                new CrudPanel.Field<Product>("lbl.nameAr", CrudPanel.Type.TEXT, p -> p.nameAr, (p, v) -> p.nameAr = v),
                new CrudPanel.Field<Product>("lbl.nameEn", CrudPanel.Type.TEXT, p -> p.nameEn, (p, v) -> p.nameEn = v),
                new CrudPanel.Field<Product>("col.category", CrudPanel.Type.CHOICE, p -> String.valueOf(p.categoryId), (p, v) -> p.categoryId = Long.parseLong(v))
                        .choices(() -> {
                            List<CrudPanel.Choice> l = new ArrayList<>();
                            for (Category c : svc.categories()) l.add(new CrudPanel.Choice(String.valueOf(c.id), c.name(I18n.isAr())));
                            return l;
                        }).required(),
                new CrudPanel.Field<Product>("col.unit", CrudPanel.Type.CHOICE, p -> p.unit, (p, v) -> p.unit = v).choices(this::unitChoices),
                new CrudPanel.Field<Product>("col.min", CrudPanel.Type.NUMBER, p -> Ui.num(p.minStock).replace(",", ""), (p, v) -> p.minStock = Ui.parse(v)),
                new CrudPanel.Field<Product>("col.price", CrudPanel.Type.NUMBER, p -> String.valueOf(p.price), (p, v) -> p.price = Ui.parse(v)),
                new CrudPanel.Field<Product>("lbl.active", CrudPanel.Type.BOOL, p -> String.valueOf(p.active), (p, v) -> p.active = Boolean.parseBoolean(v)));
        return new CrudPanel<>(Ui.t("nav.products"), svc::products, cols, fields, Product::new, p -> svc.saveProduct(user, p),
                id -> svc.deleteProduct(user, id), edit);
    }

    private JComponent suppliers(boolean edit) {
        List<CrudPanel.Column<Supplier>> cols = List.of(
                new CrudPanel.Column<>(Ui.t("lbl.name"), s -> s.name), new CrudPanel.Column<>(Ui.t("lbl.phone"), s -> s.phone),
                new CrudPanel.Column<>(Ui.t("lbl.email"), s -> s.email), new CrudPanel.Column<>(Ui.t("lbl.address"), s -> s.address),
                new CrudPanel.Column<>(Ui.t("lbl.active"), s -> Ui.yn(s.active)));
        List<CrudPanel.Field<Supplier>> fields = List.of(
                new CrudPanel.Field<Supplier>("lbl.name", CrudPanel.Type.TEXT, s -> s.name, (s, v) -> s.name = v).required(),
                new CrudPanel.Field<Supplier>("lbl.phone", CrudPanel.Type.TEXT, s -> s.phone, (s, v) -> s.phone = v),
                new CrudPanel.Field<Supplier>("lbl.email", CrudPanel.Type.TEXT, s -> s.email, (s, v) -> s.email = v),
                new CrudPanel.Field<Supplier>("lbl.address", CrudPanel.Type.TEXT, s -> s.address, (s, v) -> s.address = v),
                new CrudPanel.Field<Supplier>("lbl.active", CrudPanel.Type.BOOL, s -> String.valueOf(s.active), (s, v) -> s.active = Boolean.parseBoolean(v)));
        return new CrudPanel<>(Ui.t("nav.suppliers"), svc::suppliers, cols, fields, Supplier::new, s -> svc.saveSupplier(user, s),
                id -> svc.deleteSupplier(user, id), edit);
    }

    private JComponent customers(boolean edit) {
        List<CrudPanel.Column<Customer>> cols = List.of(
                new CrudPanel.Column<>(Ui.t("lbl.name"), s -> s.name), new CrudPanel.Column<>(Ui.t("lbl.phone"), s -> s.phone),
                new CrudPanel.Column<>(Ui.t("lbl.email"), s -> s.email), new CrudPanel.Column<>(Ui.t("lbl.address"), s -> s.address),
                new CrudPanel.Column<>(Ui.t("lbl.active"), s -> Ui.yn(s.active)));
        List<CrudPanel.Field<Customer>> fields = List.of(
                new CrudPanel.Field<Customer>("lbl.name", CrudPanel.Type.TEXT, s -> s.name, (s, v) -> s.name = v).required(),
                new CrudPanel.Field<Customer>("lbl.phone", CrudPanel.Type.TEXT, s -> s.phone, (s, v) -> s.phone = v),
                new CrudPanel.Field<Customer>("lbl.email", CrudPanel.Type.TEXT, s -> s.email, (s, v) -> s.email = v),
                new CrudPanel.Field<Customer>("lbl.address", CrudPanel.Type.TEXT, s -> s.address, (s, v) -> s.address = v),
                new CrudPanel.Field<Customer>("lbl.active", CrudPanel.Type.BOOL, s -> String.valueOf(s.active), (s, v) -> s.active = Boolean.parseBoolean(v)));
        return new CrudPanel<>(Ui.t("nav.customers"), svc::customers, cols, fields, Customer::new, s -> svc.saveCustomer(user, s),
                id -> svc.deleteCustomer(user, id), edit);
    }

    private JComponent warehouses(boolean edit) {
        List<CrudPanel.Column<Warehouse>> cols = List.of(
                new CrudPanel.Column<>(Ui.t("col.code"), w -> w.code), new CrudPanel.Column<>(Ui.t("lbl.nameAr"), w -> w.nameAr),
                new CrudPanel.Column<>(Ui.t("lbl.nameEn"), w -> w.nameEn), new CrudPanel.Column<>(Ui.t("lbl.location"), w -> w.location),
                new CrudPanel.Column<>(Ui.t("lbl.active"), w -> Ui.yn(w.active)));
        List<CrudPanel.Field<Warehouse>> fields = List.of(
                new CrudPanel.Field<Warehouse>("col.code", CrudPanel.Type.TEXT, w -> w.code, (w, v) -> w.code = v).required(),
                new CrudPanel.Field<Warehouse>("lbl.nameAr", CrudPanel.Type.TEXT, w -> w.nameAr, (w, v) -> w.nameAr = v),
                new CrudPanel.Field<Warehouse>("lbl.nameEn", CrudPanel.Type.TEXT, w -> w.nameEn, (w, v) -> w.nameEn = v),
                new CrudPanel.Field<Warehouse>("lbl.location", CrudPanel.Type.TEXT, w -> w.location, (w, v) -> w.location = v),
                new CrudPanel.Field<Warehouse>("lbl.active", CrudPanel.Type.BOOL, w -> String.valueOf(w.active), (w, v) -> w.active = Boolean.parseBoolean(v)));
        return new CrudPanel<>(Ui.t("nav.warehouses"), svc::warehouses, cols, fields, Warehouse::new, w -> svc.saveWarehouse(user, w),
                id -> svc.deleteWarehouse(user, id), edit);
    }

    private JComponent users() {
        final String[] pending = {""};
        List<CrudPanel.Column<User>> cols = List.of(
                new CrudPanel.Column<>(Ui.t("lbl.username"), u -> u.username), new CrudPanel.Column<>(Ui.t("lbl.fullName"), u -> u.fullName),
                new CrudPanel.Column<>(Ui.t("lbl.role"), u -> Ui.t("role." + u.role)), new CrudPanel.Column<>(Ui.t("lbl.active"), u -> Ui.yn(u.active)),
                new CrudPanel.Column<>(Ui.t("lbl.lastLogin"), u -> u.lastLogin == null ? "-" : u.lastLogin.toLocalDate() + " " + String.format("%02d:%02d", u.lastLogin.getHour(), u.lastLogin.getMinute())));
        List<CrudPanel.Field<User>> fields = List.of(
                new CrudPanel.Field<User>("lbl.username", CrudPanel.Type.TEXT, u -> u.username, (u, v) -> u.username = v).required(),
                new CrudPanel.Field<User>("lbl.fullName", CrudPanel.Type.TEXT, u -> u.fullName, (u, v) -> u.fullName = v).required(),
                new CrudPanel.Field<User>("lbl.role", CrudPanel.Type.CHOICE, u -> u.role.name(), (u, v) -> u.role = Role.valueOf(v)).choices(() -> {
                    List<CrudPanel.Choice> l = new ArrayList<>();
                    for (Role r : Role.values()) l.add(new CrudPanel.Choice(r.name(), Ui.t("role." + r)));
                    return l;
                }),
                new CrudPanel.Field<User>("lbl.password", CrudPanel.Type.PASSWORD, u -> "", (u, v) -> pending[0] = v),
                new CrudPanel.Field<User>("lbl.active", CrudPanel.Type.BOOL, u -> String.valueOf(u.active), (u, v) -> u.active = Boolean.parseBoolean(v)));
        return new CrudPanel<>(Ui.t("nav.users"), svc::users, cols, fields, User::new, u -> svc.saveUser(user, u, pending[0]),
                id -> svc.deleteUser(user, id), true);
    }
}
