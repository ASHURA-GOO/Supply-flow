package com.supplyflow.core;

import java.util.ArrayList;
import java.util.List;

/** Generic tabular result used by reports (desktop tables, CSV export and the mobile API). */
public class Table {
    public List<String> headers = new ArrayList<>();
    public List<List<Object>> rows = new ArrayList<>();

    public Table(String... headers) {
        for (String h : headers) this.headers.add(h);
    }

    public Table add(Object... cells) {
        List<Object> r = new ArrayList<>();
        for (Object c : cells) r.add(c);
        rows.add(r);
        return this;
    }
}
