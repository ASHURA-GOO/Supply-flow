package com.supplyflow.desktop;

import com.supplyflow.core.*;
import com.supplyflow.core.Models.User;
import java.awt.*;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Login screen with language switch. */
public class LoginFrame extends JFrame {
    private final AppService svc;
    private final Consumer<User> onSuccess;

    public LoginFrame(AppService svc, Consumer<User> onSuccess) {
        this.svc = svc;
        this.onSuccess = onSuccess;
        setIconImage(Ui.appIcon(64));
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        build();
        setSize(920, 560);
        setResizable(false);
        setLocationRelativeTo(null);
    }

    private void build() {
        setTitle(Ui.t("app.name") + " — " + Ui.t("btn.login"));
        JPanel brand = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, new Color(0x0F172A), getWidth(), getHeight(), new Color(0x1D4ED8)));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(new Color(255, 255, 255, 18));
                g2.fillOval(-80, getHeight() - 220, 320, 320);
                g2.fillOval(getWidth() - 160, -90, 260, 260);
                Ui.drawLogo(g2, getWidth() / 2 - 44, 120, 88, Ui.PRIMARY, Color.WHITE);
                g2.dispose();
            }
        };
        brand.setPreferredSize(new Dimension(400, 100));
        brand.setBorder(new EmptyBorder(240, 30, 30, 30));
        JLabel name = new JLabel(Ui.t("app.name"), SwingConstants.CENTER);
        name.setFont(Ui.font(Font.BOLD, 34f));
        name.setForeground(Color.WHITE);
        JLabel full = new JLabel(Ui.t("app.fullname"), SwingConstants.CENTER);
        full.setFont(Ui.font(Font.PLAIN, 16f));
        full.setForeground(new Color(0xBFDBFE));
        JLabel tag = new JLabel("<html><div style='text-align:center'>" + Printer.esc(Ui.t("app.tagline")) + "</div></html>", SwingConstants.CENTER);
        tag.setFont(Ui.font(Font.PLAIN, 12.5f));
        tag.setForeground(new Color(0x93C5FD));
        JPanel texts = new JPanel(new GridLayout(3, 1, 0, 6));
        texts.setOpaque(false);
        texts.add(name);
        texts.add(full);
        texts.add(tag);
        brand.add(texts, BorderLayout.CENTER);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(new EmptyBorder(30, 50, 30, 50));
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(5, 0, 5, 0);

        JButton lang = Ui.secondary(I18n.isAr() ? "English" : "العربية");
        lang.addActionListener(e -> {
            I18n.setArabic(!I18n.isAr());
            Ui.applyDialogTexts();
            build();
            revalidate();
            repaint();
        });
        JPanel langRow = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
        langRow.setOpaque(false);
        langRow.add(lang);
        g.gridy = 0;
        form.add(langRow, g);

        JLabel welcome = Ui.title(Ui.t("login.welcome"));
        welcome.setFont(Ui.font(Font.BOLD, 26f));
        g.gridy = 1;
        g.insets = new Insets(26, 0, 2, 0);
        form.add(welcome, g);
        g.gridy = 2;
        g.insets = new Insets(0, 0, 18, 0);
        form.add(Ui.muted(Ui.t("login.sub")), g);

        JTextField user = Ui.field(20);
        user.setPreferredSize(new Dimension(280, 40));
        JPasswordField pass = new JPasswordField(20);
        pass.setFont(Ui.font(Font.PLAIN, 14f));
        pass.setPreferredSize(new Dimension(280, 40));
        pass.setBorder(user.getBorder());
        g.insets = new Insets(6, 0, 2, 0);
        g.gridy = 3;
        form.add(Ui.bold(Ui.t("lbl.username")), g);
        g.gridy = 4;
        g.insets = new Insets(0, 0, 8, 0);
        form.add(user, g);
        g.gridy = 5;
        g.insets = new Insets(6, 0, 2, 0);
        form.add(Ui.bold(Ui.t("lbl.password")), g);
        g.gridy = 6;
        g.insets = new Insets(0, 0, 8, 0);
        form.add(pass, g);

        JLabel msg = new JLabel(" ");
        msg.setForeground(Ui.DANGER);
        g.gridy = 7;
        form.add(msg, g);

        JButton login = Ui.primary(Ui.t("btn.login"));
        login.setPreferredSize(new Dimension(280, 44));
        Runnable go = () -> {
            try {
                User u = svc.login(user.getText(), new String(pass.getPassword()));
                dispose();
                onSuccess.accept(u);
            } catch (AppException ex) {
                msg.setText(ex.message(I18n.isAr()));
                pass.setText("");
            }
        };
        login.addActionListener(e -> go.run());
        pass.addActionListener(e -> go.run());
        user.addActionListener(e -> pass.requestFocusInWindow());
        g.gridy = 8;
        g.insets = new Insets(6, 0, 6, 0);
        form.add(login, g);

        JLabel hint = Ui.muted(Ui.t("login.hint"));
        hint.setFont(Ui.font(Font.PLAIN, 12f));
        g.gridy = 9;
        g.insets = new Insets(14, 0, 0, 0);
        form.add(hint, g);

        JPanel root = new JPanel(new BorderLayout());
        root.add(brand, BorderLayout.LINE_START);
        root.add(form, BorderLayout.CENTER);
        setContentPane(root);
        Ui.orient(root);
        getRootPane().setDefaultButton(login);
        revalidate();
    }
}
