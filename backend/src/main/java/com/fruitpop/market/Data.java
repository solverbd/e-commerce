package com.fruitpop.market;

import static org.springframework.http.HttpStatus.*;

import java.sql.Timestamp;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
class Data {

    final JdbcTemplate sql;

    Data(JdbcTemplate sql) {
        this.sql = sql;
    }

    List<Map<String, Object>> rows(String query, Object... args) {
        return sql.query(
            query,
            (rs, index) -> {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                    String[] words = rs.getMetaData().getColumnLabel(i).toLowerCase(Locale.ROOT).split("_");
                    String key = words[0];
                    for (int j = 1; j < words.length; j++) key +=
                        Character.toUpperCase(words[j].charAt(0)) + words[j].substring(1);
                    Object value = rs.getObject(i);
                    if (value instanceof Timestamp ts) value = ts.toInstant().toString();
                    else if (value instanceof java.time.LocalDateTime dt) value = dt
                        .toInstant(java.time.ZoneOffset.UTC)
                        .toString();
                    row.put(key, value);
                }
                return row;
            },
            args
        );
    }

    Map<String, Object> one(String q, Object... args) {
        var r = rows(q, args);
        if (r.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "Not found.");
        return r.get(0);
    }

    String engine() {
        return sql.execute(
            (org.springframework.jdbc.core.ConnectionCallback<String>) c ->
                c.getMetaData().getDatabaseProductName()
        );
    }

    int count(String q, Object... args) {
        return sql.queryForObject(q, Integer.class, args);
    }

    int write(String q, Object... args) {
        return sql.update(q, args);
    }

    Map<String, Object> settings() {
        return one("SELECT * FROM site_settings WHERE id=1");
    }

    static String val(Map<String, ?> b, String k) {
        Object v = b.get(k);
        return v == null ? "" : String.valueOf(v).strip();
    }

    static String field(Map<String, ?> b, String k, int min, int max) {
        String v = val(b, k);
        require(
            v.length() >= min && v.length() <= max,
            "Please check the " + k + " field (" + min + "–" + max + " characters)."
        );
        return v;
    }

    static int num(Map<String, ?> b, String k, int min, int max) {
        try {
            int n = Integer.parseInt(val(b, k));
            if (n >= min && n <= max) return n;
        } catch (NumberFormatException ignored) {}
        throw bad("Invalid " + k + ". Expected " + min + "–" + max + ".");
    }

    static boolean yes(Map<String, ?> b, String k) {
        return Boolean.TRUE.equals(b.get(k)) || "1".equals(val(b, k)) || "true".equalsIgnoreCase(val(b, k));
    }

    static void require(boolean condition, String message) {
        if (!condition) throw bad(message);
    }

    static ResponseStatusException bad(String msg) {
        return new ResponseStatusException(BAD_REQUEST, msg);
    }

    static String phone(Map<String, ?> b) {
        String p = val(b, "phone").replaceAll("[\\s()-]", "").replaceFirst("^(\\+?88)", "");
        require(p.matches("01[3-9][0-9]{8}"), "Enter a valid Bangladeshi mobile number (01XXXXXXXXX).");
        return p;
    }

    static final List<String> CATEGORIES = List.of("Tropical", "Berries", "Citrus", "Orchard", "Exotic");
    static final List<String> AREAS = List.of(
        "Dhanmondi",
        "Banani",
        "Gulshan",
        "Mirpur",
        "Mohammadpur",
        "Uttara",
        "Tejgaon",
        "Bashundhara",
        "Badda",
        "Old Dhaka",
        "Other Dhaka area"
    );
    static final List<String> COURIERS = List.of("steadfast", "redx", "pathao");
    static final Map<String, String> PHOTOS = Map.of(
        "mango",
        "#fff0bd",
        "strawberries",
        "#ffe0e8",
        "oranges",
        "#ffe6cf",
        "kiwi",
        "#e5efcd",
        "bananas",
        "#fff1c9",
        "apples",
        "#ffe4db",
        "dragon",
        "#f0dff4",
        "pineapple",
        "#f6ebc2",
        "blueberries",
        "#e5e2f5",
        "pomegranate",
        "#f9dce1"
    );
}
