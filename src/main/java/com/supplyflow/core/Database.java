package com.supplyflow.core;

import com.supplyflow.core.Models.*;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** In-memory image of all tables; persisted by {@link Store}. */
public class Database implements Serializable {
    private static final long serialVersionUID = 1L;
    public final List<User> users = new ArrayList<>();
    public final List<Category> categories = new ArrayList<>();
    public final List<Product> products = new ArrayList<>();
    public final List<Supplier> suppliers = new ArrayList<>();
    public final List<Customer> customers = new ArrayList<>();
    public final List<Warehouse> warehouses = new ArrayList<>();
    public final List<Document> documents = new ArrayList<>();
    public final List<Movement> movements = new ArrayList<>();
    public final List<AuditEntry> audit = new ArrayList<>();
    /** key = warehouseId:productId  ->  quantity on hand. */
    public final Map<String, Double> stock = new HashMap<>();
    public final Map<String, Long> seq = new HashMap<>();

    public long nextId(String table) {
        return seq.merge(table, 1L, Long::sum);
    }

    public static String stockKey(long warehouseId, long productId) {
        return warehouseId + ":" + productId;
    }
}
