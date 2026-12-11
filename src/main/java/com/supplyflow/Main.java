package com.supplyflow;

import com.supplyflow.core.*;
import com.supplyflow.desktop.*;
import com.supplyflow.web.WebServer;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import javax.swing.SwingUtilities;

/**
 * Entry point.
 *   java -jar SupplyFlow.jar                 desktop app + mobile web server
 *   java -jar SupplyFlow.jar --server        mobile web server only (no window)
 *   options: --port 8080  --data data  --lang ar|en  --local-only  --no-web
 */
public final class Main {
    private Main() {}

    public static void main(String[] args) throws Exception {
        int port = 8080;
        Path data = Paths.get("data");
        boolean serverOnly = false, localOnly = false, noWeb = false, selfTest = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--port": port = Integer.parseInt(args[++i]); break;
                case "--data": data = Paths.get(args[++i]); break;
                case "--lang": I18n.setArabic("ar".equalsIgnoreCase(args[++i])); break;
                case "--server": serverOnly = true; break;
                case "--local-only": localOnly = true; break;
                case "--no-web": noWeb = true; break;
                case "--selftest": selfTest = true; break;
                default: System.out.println("Unknown option: " + args[i]);
            }
        }
        if (selfTest) {
            System.exit(SelfTest.run() ? 0 : 1);
        }
        AppService svc = new AppService(new Store(data));
        List<String> urls = new ArrayList<>();
        if (!noWeb) {
            try {
                WebServer ws = new WebServer(svc, port, localOnly);
                ws.start();
                urls.addAll(urlsFor(ws.port(), localOnly));
                System.out.println("Mobile web app running at:");
                for (String u : urls) System.out.println("   " + u);
            } catch (Exception e) {
                System.out.println("Could not start the mobile web server: " + e.getMessage());
            }
        }
        if (serverOnly) {
            System.out.println("Server-only mode. Press Ctrl+C to stop.");
            Thread.currentThread().join();
            return;
        }
        final List<String> shown = urls;
        SwingUtilities.invokeLater(() -> {
            Ui.installLookAndFeel();
            showLogin(svc, shown);
        });
    }

    private static void showLogin(AppService svc, List<String> urls) {
        new LoginFrame(svc, user -> {
            MainFrame f = new MainFrame(svc, user, urls, () -> showLogin(svc, urls));
            f.setVisible(true);
        }).setVisible(true);
    }

    static List<String> urlsFor(int port, boolean localOnly) {
        List<String> l = new ArrayList<>();
        l.add("http://localhost:" + port + "/");
        if (localOnly) return l;
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && !a.isLinkLocalAddress()) l.add("http://" + a.getHostAddress() + ":" + port + "/");
                }
            }
        } catch (Exception ignored) { }
        return l;
    }
}
