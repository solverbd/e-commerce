package com.fruitpop.market.utility;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

import java.util.*;
import org.springframework.web.server.ResponseStatusException;

public final class Inputs {
    private Inputs() {}

    public static String val(Map<String, ?> b, String k) {
        Object v = b.get(k);
        return v == null ? "" : String.valueOf(v).strip();
    }

    public static String field(Map<String, ?> b, String k, int min, int max) {
        String v = val(b, k);
        require(
            v.length() >= min && v.length() <= max,
            "Please check the " + k + " field (" + min + "–" + max + " characters)."
        );
        return v;
    }

    public static int num(Map<String, ?> b, String k, int min, int max) {
        try {
            int n = Integer.parseInt(val(b, k));
            if (n >= min && n <= max) return n;
        } catch (NumberFormatException ignored) {}
        throw bad("Invalid " + k + ". Expected " + min + "–" + max + ".");
    }

    public static boolean yes(Map<String, ?> b, String k) {
        return Boolean.TRUE.equals(b.get(k)) || "1".equals(val(b, k)) || "true".equalsIgnoreCase(val(b, k));
    }

    public static void require(boolean condition, String message) {
        if (!condition) throw bad(message);
    }

    public static ResponseStatusException bad(String msg) {
        return new ResponseStatusException(BAD_REQUEST, msg);
    }

    public static String phone(Map<String, ?> b) {
        String p = val(b, "phone").replaceAll("[\\s()-]", "").replaceFirst("^(\\+?88)", "");
        require(p.matches("01[3-9][0-9]{8}"), "Enter a valid Bangladeshi mobile number (01XXXXXXXXX).");
        return p;
    }

    public static final List<String> CATEGORIES = List.of("Tropical", "Berries", "Citrus", "Orchard", "Exotic");
    public static final List<String> AREAS = List.of(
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
    public static final List<String> COURIERS = List.of("steadfast", "redx", "pathao");
    public static final Map<String, String> PHOTOS = Map.of(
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
