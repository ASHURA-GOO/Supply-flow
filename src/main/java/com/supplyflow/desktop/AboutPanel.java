package com.supplyflow.desktop;

import com.supplyflow.core.*;
import com.supplyflow.core.Models.Role;
import com.supplyflow.core.Models.User;
import java.awt.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** System identity, aim and services, roles matrix, mobile access info, password change and backup. */
public class AboutPanel extends JPanel implements Refreshable {
    private final AppService svc;
    private final User user;
    private final List<String> mobileUrls;

    public AboutPanel(AppService svc, User user, List<String> mobileUrls) {
        super(new BorderLayout());
        this.svc = svc;
        this.user = user;
        this.mobileUrls = mobileUrls;
        setBackground(Ui.BG);
        build();
    }

    private static JTextArea text(String s) {
        JTextArea a = new JTextArea(s);
        a.setEditable(false);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setOpaque(false);
        a.setFont(Ui.font(Font.PLAIN, 13.5f));
        a.setForeground(Ui.TEXT);
        a.setBorder(new EmptyBorder(6, 0, 0, 0));
        return a;
    }

    private JPanel section(String title, JComponent body) {
        JPanel c = Ui.card();
        JLabel h = Ui.bold(title);
        h.setFont(Ui.font(Font.BOLD, 15f));
        h.setForeground(Ui.PRIMARY);
        c.add(h, BorderLayout.PAGE_START);
        c.add(body, BorderLayout.CENTER);
        return c;
    }

    private void build() {
        JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setOpaque(false);
        col.setBorder(new EmptyBorder(18, 22, 18, 22));

        JLabel title = Ui.title(Ui.t("app.name") + " — " + Ui.t("app.fullname"));
        JPanel tp = new JPanel(new BorderLayout());
        tp.setOpaque(false);
        tp.add(title, BorderLayout.LINE_START);
        tp.add(Ui.muted(Ui.t("lbl.version") + " " + AppService.APP_VERSION), BorderLayout.LINE_END);
        col.add(tp);
        col.add(Box.createVerticalStrut(12));

        col.add(section(Ui.t("about.aimTitle"), text(Ui.t("about.aim"))));
        col.add(Box.createVerticalStrut(12));
        col.add(section(Ui.t("about.servicesTitle"), text(Ui.t("about.services"))));
        col.add(Box.createVerticalStrut(12));

        DataTable roles = new DataTable();
        Table t = new Table(Ui.t("lbl.role"), Ui.t("perm.view"), Ui.t("perm.post"), Ui.t("perm.cancel"), Ui.t("perm.master"), Ui.t("perm.users"));
        for (Role r : Role.values()) {
            t.add(Ui.t("role." + r), Ui.yn(true), Ui.yn(Perm.canPost(r)), Ui.yn(Perm.canCancel(r)), Ui.yn(Perm.canEditMaster(r)), Ui.yn(Perm.canManageUsers(r)));
        }
        roles.setData(t);
        JScrollPane rs = Ui.scroll(roles);
        rs.setPreferredSize(new Dimension(400, 4 * 34 + 44));
        col.add(section(Ui.t("about.rolesTitle"), rs));
        col.add(Box.createVerticalStrut(12));

        StringBuilder sb = new StringBuilder(Ui.t("about.mobile")).append("\n\n");
        if (mobileUrls.isEmpty()) sb.append(Ui.t("about.mobileOff"));
        for (String u : mobileUrls) sb.append("   ").append(u).append("\n");
        sb.append("\n").append(Ui.t("about.data")).append(": ").append(svc.dataDir().toAbsolutePath());
        col.add(section(Ui.t("about.mobileTitle"), text(sb.toString())));
        col.add(Box.createVerticalStrut(12));

        col.add(buildAppearanceSection());
        col.add(Box.createVerticalStrut(12));

        JPanel acts = new JPanel(new FlowLayout(FlowLayout.LEADING, 10, 6));
        acts.setOpaque(false);
        JButton pw = Ui.primary(Ui.t("btn.changePw"));
        pw.addActionListener(e -> changePassword());
        acts.add(pw);
        if (Perm.canBackup(user.role)) {
            JButton bk = Ui.secondary(Ui.t("btn.backup"));
            bk.addActionListener(e -> {
                try {
                    Ui.info(this, Ui.t("msg.backupDone") + "\n" + svc.backup(user));
                } catch (RuntimeException ex) {
                    Ui.error(this, ex);
                }
            });
            acts.add(bk);
        }
        col.add(section(Ui.t("about.accountTitle"), acts));

        removeAll();
        JScrollPane sp = new JScrollPane(col);
        sp.setBorder(null);
        sp.getViewport().setBackground(Ui.BG);
        sp.getVerticalScrollBar().setUnitIncrement(18);
        add(sp, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    private void changePassword() {
        JPasswordField oldPw = new JPasswordField(16);
        JPasswordField newPw = new JPasswordField(16);
        JPanel p = new JPanel(new GridLayout(0, 1, 6, 6));
        p.add(new JLabel(Ui.t("lbl.oldPassword")));
        p.add(oldPw);
        p.add(new JLabel(Ui.t("lbl.newPassword")));
        p.add(newPw);
        Ui.orient(p);
        if (JOptionPane.showConfirmDialog(this, p, Ui.t("btn.changePw"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try {
            svc.changePassword(user, new String(oldPw.getPassword()), new String(newPw.getPassword()));
            Ui.info(this, Ui.t("msg.pwChanged"));
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    @Override
    public void refresh() { }

    private JPanel buildAppearanceSection() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(6, 0, 0, 0));

        String fontLabel = Ui.t("lbl.fontSize");

        // Font size buttons
        ButtonGroup groupFont = new ButtonGroup();

        JRadioButton smallBtn = new JRadioButton("Small");
        JRadioButton normalBtn = new JRadioButton("Normal");
        JRadioButton largeBtn = new JRadioButton("Large");

        JRadioButton comboBtn = new JRadioButton("Compact");
        JRadioButton normalLayoutBtn = new JRadioButton("Standard");

        groupFont.add(smallBtn);
        groupFont.add(normalBtn);
        groupFont.add(largeBtn);

        smallBtn.setSelected(Ui.FONT_SCALE < 0.95f);
        normalBtn.setSelected(Math.abs(Ui.FONT_SCALE - 1.0f) < 0.05f);
        largeBtn.setSelected(Ui.FONT_SCALE > 1.05f);

        java.awt.event.ActionListener fontListener = e -> {
            Object source = e.getSource();
            if (source == smallBtn) Ui.FONT_SCALE = 0.9f;
            else if (source == largeBtn) Ui.FONT_SCALE = 1.1f;
            else Ui.FONT_SCALE = 1.0f;

            // Refresh the whole frame to apply new font size
            SwingUtilities.getWindowAncestor(this).dispose();
        };

        smallBtn.addActionListener(fontListener);
        normalBtn.addActionListener(fontListener);
        largeBtn.addActionListener(fontListener);

        p.add(new JLabel(fontLabel + ": "));
        p.add(smallBtn);
        p.add(normalBtn);
        p.add(largeBtn);

        p.add(Box.createHorizontalStrut(20));

        // Sidebar compact toggle
        JCheckBox compactCheck = new JCheckBox(Ui.t("lbl.compact"));
        compactCheck.setSelected(Ui.SIDEBAR_COMPACT);
        compactCheck.addActionListener(e -> {
            Ui.SIDEBAR_COMPACT = compactCheck.isSelected();
            SwingUtilities.getWindowAncestor(this).dispose();
        });
        p.add(compactCheck);

        return section(Ui.t("about.appearance"), p);
    }
}
