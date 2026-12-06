package com.zeronotzeroit.zcommerce.utility;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;

import java.math.*;
import java.time.*;
import java.util.*;

public final class MarketRules {
    private MarketRules() {}

    public static final List<String> UNITS = List.of("kg", "g", "250 g", "500 g", "piece", "set", "dozen", "মণ", "box", "pack", "pair", "roll", "bottle");
    public static final Map<String, Integer> MASS = Map.of(
        "kg",
        1000,
        "g",
        1,
        "250 g",
        250,
        "500 g",
        500,
        "মণ",
        40000
    );
    public static final List<String> LAYOUTS = List.of("Harvest", "Classic", "Minimal");
    public static final ZoneId ZONE = ZoneId.of("Asia/Dhaka");

    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    public static String id() {
        return UUID.randomUUID().toString();
    }

    public static String number(String prefix) {
        return (
            prefix +
            "-" +
            UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase(Locale.ROOT)
        );
    }

    public static BigDecimal amount(Object value) {
        try {
            var n = new BigDecimal(Objects.toString(value, "0")).setScale(2, RoundingMode.UNNECESSARY);
            require(
                n.signum() >= 0 && n.compareTo(new BigDecimal("999999999999.99")) <= 0,
                "Amount out of range."
            );
            return n;
        } catch (ArithmeticException | NumberFormatException e) {
            throw bad("Use a nonnegative BDT amount with at most two decimal places.");
        }
    }

    public static LocalDate day(String value) {
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            throw bad("Choose a valid date.");
        }
    }

    public static String email(Map<String, ?> b) {
        String e = field(b, "email", 5, 120).toLowerCase(Locale.ROOT);
        require(e.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"), "Enter a valid email address.");
        return e;
    }

    public static String color(String v) {
        require(v.matches("#[0-9a-fA-F]{6}"), "Choose a six-digit hex color.");
        return v;
    }

    public static int grams(String unit, int g) {
        require(UNITS.contains(unit), "Invalid selling unit.");
        return MASS.getOrDefault(unit, g);
    }

    public static int fee(Map<String, Object> cfg, BigDecimal subtotal, long grams) {
        if (subtotal.compareTo(amount(cfg.get("freeShipping"))) >= 0) return 0;
        long excess = Math.max(0L, grams - num(cfg, "baseGrams", 1, 1000000)),
            step = num(cfg, "stepGrams", 100, 1000000);
        long fee =
            num(cfg, "deliveryFee", 0, 10000) + ((excess + step - 1) / step) * num(cfg, "stepFee", 0, 10000);
        require(fee <= 100000000, "Parcel is too large; request a quotation.");
        return (int) fee;
    }

    public static boolean eligible(Map<String, Object> cfg, Object vendor) {
        return !"Single".equals(cfg.get("vendorMode")) || Objects.equals(vendor, cfg.get("singleShop"));
    }
}
