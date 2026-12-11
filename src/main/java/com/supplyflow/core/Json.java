package com.supplyflow.core;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDate;
import java.time.temporal.TemporalAccessor;
import java.util.*;

/** Minimal JSON writer/parser (no external libraries). */
public final class Json {
    private static final Set<String> HIDDEN = Set.of("passwordHash", "salt");

    private Json() {}

    // ------------------------------------------------------------------ writer
    public static String stringify(Object o) {
        StringBuilder sb = new StringBuilder();
        write(sb, o);
        return sb.toString();
    }

    private static void write(StringBuilder sb, Object o) {
        if (o == null) {
            sb.append("null");
        } else if (o instanceof CharSequence || o instanceof Enum || o instanceof TemporalAccessor || o instanceof Character) {
            quote(sb, o.toString());
        } else if (o instanceof Boolean) {
            sb.append(o);
        } else if (o instanceof Number) {
            double d = ((Number) o).doubleValue();
            if (o instanceof Double || o instanceof Float) {
                if (Double.isNaN(d) || Double.isInfinite(d)) sb.append('0');
                else if (d == Math.rint(d) && Math.abs(d) < 1e15) sb.append((long) d);
                else sb.append(d);
            } else {
                sb.append(o);
            }
        } else if (o instanceof Map) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                if (!first) sb.append(',');
                first = false;
                quote(sb, String.valueOf(e.getKey()));
                sb.append(':');
                write(sb, e.getValue());
            }
            sb.append('}');
        } else if (o.getClass().isArray()) {
            sb.append('[');
            int n = java.lang.reflect.Array.getLength(o);
            for (int i = 0; i < n; i++) {
                if (i > 0) sb.append(',');
                write(sb, java.lang.reflect.Array.get(o, i));
            }
            sb.append(']');
        } else if (o instanceof Collection) {
            sb.append('[');
            boolean first = true;
            for (Object x : (Collection<?>) o) {
                if (!first) sb.append(',');
                first = false;
                write(sb, x);
            }
            sb.append(']');
        } else {
            sb.append('{');
            boolean first = true;
            for (Field f : o.getClass().getFields()) {
                if (Modifier.isStatic(f.getModifiers()) || HIDDEN.contains(f.getName())) continue;
                try {
                    if (!first) sb.append(',');
                    first = false;
                    quote(sb, f.getName());
                    sb.append(':');
                    write(sb, f.get(o));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
            sb.append('}');
        }
    }

    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
    }

    // ------------------------------------------------------------------ parser
    public static Object parse(String s) {
        Parser p = new Parser(s);
        p.ws();
        Object v = p.value();
        p.ws();
        if (p.i != s.length()) throw new IllegalArgumentException("Trailing data");
        return v;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObject(String s) {
        Object o = parse(s);
        if (!(o instanceof Map)) throw new IllegalArgumentException("Object expected");
        return (Map<String, Object>) o;
    }

    private static final class Parser {
        final String s;
        int i;
        Parser(String s) { this.s = s; }

        void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

        char peek() {
            if (i >= s.length()) throw new IllegalArgumentException("Unexpected end");
            return s.charAt(i);
        }

        Object value() {
            char c = peek();
            if (c == '{') return object();
            if (c == '[') return array();
            if (c == '"') return string();
            if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (s.startsWith("null", i)) { i += 4; return null; }
            int st = i;
            while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
            if (st == i) throw new IllegalArgumentException("Bad JSON at " + i);
            return Double.valueOf(s.substring(st, i));
        }

        Map<String, Object> object() {
            Map<String, Object> m = new LinkedHashMap<>();
            i++;
            ws();
            if (peek() == '}') { i++; return m; }
            while (true) {
                ws();
                String k = string();
                ws();
                if (peek() != ':') throw new IllegalArgumentException("':' expected");
                i++;
                ws();
                m.put(k, value());
                ws();
                char c = peek();
                i++;
                if (c == '}') return m;
                if (c != ',') throw new IllegalArgumentException("',' expected");
            }
        }

        List<Object> array() {
            List<Object> l = new ArrayList<>();
            i++;
            ws();
            if (peek() == ']') { i++; return l; }
            while (true) {
                ws();
                l.add(value());
                ws();
                char c = peek();
                i++;
                if (c == ']') return l;
                if (c != ',') throw new IllegalArgumentException("',' expected");
            }
        }

        String string() {
            if (peek() != '"') throw new IllegalArgumentException("String expected");
            i++;
            StringBuilder sb = new StringBuilder();
            while (true) {
                char c = peek();
                i++;
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    char e = peek();
                    i++;
                    switch (e) {
                        case 'n': sb.append('\n'); break;
                        case 't': sb.append('\t'); break;
                        case 'r': sb.append('\r'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'u':
                            sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                            break;
                        default: sb.append(e);
                    }
                } else {
                    sb.append(c);
                }
            }
        }
    }

    // ------------------------------------------------------------------ helpers
    public static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }

    public static double num(Object o) {
        if (o instanceof Number) return ((Number) o).doubleValue();
        try {
            return o == null || String.valueOf(o).isBlank() ? 0 : Double.parseDouble(String.valueOf(o).trim());
        } catch (NumberFormatException e) {
            throw new AppException("err.number", o);
        }
    }

    public static long lng(Object o) { return (long) num(o); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void fill(Object target, Map<String, Object> m) {
        for (Field f : target.getClass().getFields()) {
            int mod = f.getModifiers();
            if (Modifier.isStatic(mod) || Modifier.isFinal(mod) || HIDDEN.contains(f.getName()) || !m.containsKey(f.getName())) continue;
            Object v = m.get(f.getName());
            Class<?> t = f.getType();
            try {
                if (t == String.class) f.set(target, str(v));
                else if (t == long.class) f.setLong(target, lng(v));
                else if (t == int.class) f.setInt(target, (int) lng(v));
                else if (t == double.class) f.setDouble(target, num(v));
                else if (t == boolean.class) f.setBoolean(target, v instanceof Boolean ? (Boolean) v : "true".equalsIgnoreCase(str(v)));
                else if (t.isEnum()) f.set(target, Enum.valueOf((Class<Enum>) t, str(v)));
                else if (t == LocalDate.class) f.set(target, LocalDate.parse(str(v)));
            } catch (AppException e) {
                throw e;
            } catch (RuntimeException | IllegalAccessException e) {
                throw new AppException("err.badrequest");
            }
        }
    }
}
