package com.supplyflow.core;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** All persistent domain classes (they map 1:1 to the tables of the database diagram). */
public final class Models {
    private Models() {}

    public enum Role { ADMIN, MANAGER, STOREKEEPER, VIEWER }
    public enum DocType { RECEIPT, ISSUE }
    public enum DocStatus { POSTED, CANCELLED }
    public enum MoveKind { RECEIPT, ISSUE, REVERSE_RECEIPT, REVERSE_ISSUE }

    public interface Named { String name(boolean ar); }

    public abstract static class Entity implements Serializable {
        private static final long serialVersionUID = 1L;
        public long id;
    }

    private static String pick(boolean ar, String nameAr, String nameEn) {
        String a = nameAr == null ? "" : nameAr.trim();
        String e = nameEn == null ? "" : nameEn.trim();
        if (ar) return a.isEmpty() ? e : a;
        return e.isEmpty() ? a : e;
    }

    public static class User extends Entity implements Named {
        private static final long serialVersionUID = 1L;
        public String username = "";
        public String fullName = "";
        public String passwordHash = "";
        public String salt = "";
        public Role role = Role.VIEWER;
        public boolean active = true;
        public LocalDateTime createdAt = LocalDateTime.now();
        public LocalDateTime lastLogin;
        public String name(boolean ar) { return fullName; }
    }

    public static class Category extends Entity implements Named {
        private static final long serialVersionUID = 1L;
        public String nameAr = "";
        public String nameEn = "";
        public String name(boolean ar) { return pick(ar, nameAr, nameEn); }
    }

    public static class Product extends Entity implements Named {
        private static final long serialVersionUID = 1L;
        public String code = "";
        public String nameAr = "";
        public String nameEn = "";
        public long categoryId;
        public String unit = "PCS";
        public double minStock;
        public double price;
        public boolean active = true;
        public String name(boolean ar) { return pick(ar, nameAr, nameEn); }
    }

    public static class Supplier extends Entity implements Named {
        private static final long serialVersionUID = 1L;
        public String name = "";
        public String phone = "";
        public String email = "";
        public String address = "";
        public boolean active = true;
        public String name(boolean ar) { return name; }
    }

    public static class Customer extends Entity implements Named {
        private static final long serialVersionUID = 1L;
        public String name = "";
        public String phone = "";
        public String email = "";
        public String address = "";
        public boolean active = true;
        public String name(boolean ar) { return name; }
    }

    public static class Warehouse extends Entity implements Named {
        private static final long serialVersionUID = 1L;
        public String code = "";
        public String nameAr = "";
        public String nameEn = "";
        public String location = "";
        public boolean active = true;
        public String name(boolean ar) { return pick(ar, nameAr, nameEn); }
    }

    public static class Line implements Serializable {
        private static final long serialVersionUID = 1L;
        public long productId;
        public double qty;
        public double unitPrice;
        public Line() {}
        public Line(long productId, double qty, double unitPrice) {
            this.productId = productId;
            this.qty = qty;
            this.unitPrice = unitPrice;
        }
        public double total() { return AppService.round(qty * unitPrice); }
    }

    /** Header of a receiving note (from a supplier) or a supply/issue note (to a customer). */
    public static class Document extends Entity {
        private static final long serialVersionUID = 1L;
        public String number = "";
        public DocType type = DocType.RECEIPT;
        public LocalDate date = LocalDate.now();
        public long partyId;
        public long warehouseId;
        public String reference = "";
        public String notes = "";
        public long userId;
        public DocStatus status = DocStatus.POSTED;
        public LocalDateTime createdAt = LocalDateTime.now();
        public List<Line> lines = new ArrayList<>();
        public double total() {
            double t = 0;
            for (Line l : lines) t += l.total();
            return AppService.round(t);
        }
    }

    public static class Movement extends Entity {
        private static final long serialVersionUID = 1L;
        public long docId;
        public String docNumber = "";
        public MoveKind kind = MoveKind.RECEIPT;
        public long productId;
        public long warehouseId;
        public double qty;
        public double balanceAfter;
        public long userId;
        public LocalDateTime time = LocalDateTime.now();
    }

    public static class AuditEntry extends Entity {
        private static final long serialVersionUID = 1L;
        public LocalDateTime time = LocalDateTime.now();
        public String username = "";
        public String action = "";
        public String details = "";
    }
}
