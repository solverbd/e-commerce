package com.fruitpop.market;

import static com.fruitpop.market.Data.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
class Studio {

    final Data db;

    Studio(Data db) {
        this.db = db;
    }

    static final List<String> UNITS = List.of("kg", "g", "250 g", "500 g", "piece", "set", "dozen", "মণ");
    static final Map<String, Integer> MASS = Map.of(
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
    static final List<String> LAYOUTS = List.of("Harvest", "Classic", "Minimal");
    static final ZoneId ZONE = ZoneId.of("Asia/Dhaka");

    static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    static String id() {
        return UUID.randomUUID().toString();
    }

    static String number(String prefix) {
        return (
            prefix +
            "-" +
            UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase(Locale.ROOT)
        );
    }

    static BigDecimal amount(Object value) {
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

    static LocalDate day(String value) {
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            throw bad("Choose a valid date.");
        }
    }

    static String email(Map<String, ?> b) {
        String e = field(b, "email", 5, 120).toLowerCase(Locale.ROOT);
        require(e.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"), "Enter a valid email address.");
        return e;
    }

    static String color(String v) {
        require(v.matches("#[0-9a-fA-F]{6}"), "Choose a six-digit hex color.");
        return v;
    }

    static int grams(String unit, int g) {
        require(UNITS.contains(unit), "Invalid selling unit.");
        return MASS.getOrDefault(unit, g);
    }

    static int fee(Map<String, Object> cfg, BigDecimal subtotal, long grams) {
        if (subtotal.compareTo(amount(cfg.get("freeShipping"))) >= 0) return 0;
        long excess = Math.max(0L, grams - num(cfg, "baseGrams", 1, 1000000)),
            step = num(cfg, "stepGrams", 100, 1000000);
        long fee =
            num(cfg, "deliveryFee", 0, 10000) + ((excess + step - 1) / step) * num(cfg, "stepFee", 0, 10000);
        require(fee <= 100000000, "Parcel is too large; request a quotation.");
        return (int) fee;
    }

    static boolean eligible(Map<String, Object> cfg, Object vendor) {
        return !"Single".equals(cfg.get("vendorMode")) || Objects.equals(vendor, cfg.get("singleShop"));
    }

    Map<String, Object> lockPolicy() {
        return db.one("SELECT * FROM market_policy WHERE id=1 FOR UPDATE");
    }

    Map<String, Object> policy() {
        return db.one("SELECT * FROM market_policy WHERE id=1");
    }

    Map<String, Object> publicSettings() {
        var c = db.settings();
        var p = policy();
        for (var k : List.of(
            "vendorMode",
            "singleShop",
            "theme",
            "accent",
            "baseGrams",
            "stepGrams",
            "stepFee"
        ))
            c.put(k, p.get(k));
        return c;
    }

    void seed(boolean demo) {
        // Additive chart upgrade, including stores whose policy already exists.
        db.write(
            "INSERT INTO gl_accounts(code,name,kind) VALUES('5300','Customer coupon discounts','Expense') ON DUPLICATE KEY UPDATE code=code"
        );
        if (db.count("SELECT COUNT(*) FROM market_policy") != 0) return;
        db.write(
            "INSERT INTO market_policy VALUES(1,'Multi','','Orchard','#245743',3000,1000,20,10,'Harvest','Thank you for shopping the harvest.',false,24,7,NULL)"
        );
        String[][] accounts = {
            { "1000", "Cash on hand", "Asset" },
            { "1010", "Bank & gateway clearing", "Asset" },
            { "1100", "Accounts receivable", "Asset" },
            { "1200", "Fruit inventory", "Asset" },
            { "2000", "Vendor payables", "Liability" },
            { "2100", "Customer advances", "Liability" },
            { "2200", "Other payables", "Liability" },
            { "3000", "Owner capital / opening equity", "Equity" },
            { "4000", "Fruit sales", "Income" },
            { "4100", "Marketplace commission", "Income" },
            { "4200", "Delivery income", "Income" },
            { "5000", "Cost of goods sold", "Expense" },
            { "5100", "Payroll expense", "Expense" },
            { "5200", "Operating expenses", "Expense" },
        };
        for (var a : accounts) db.write("INSERT INTO gl_accounts VALUES(?,?,?)", a[0], a[1], a[2]);
        db.write(
            "INSERT INTO fruit_rules SELECT id,CASE WHEN badge<>'' THEN true ELSE false END,20,0 FROM fruits"
        );
        if (demo) {
            for (var v : List.of(
                new String[] { "mango", "Mira", "5", "Sweet, fragrant mangoes that ripened beautifully." },
                new String[] { "strawberry", "Nadia", "5", "Lovely with yogurt. A fresh little treat." },
                new String[] { "orange", "Arif", "4", "Juicy and easy to peel." },
                new String[] { "kiwi", "Tara", "5", "A bright, tangy addition to breakfast." }
            )) {
                if (db.count("SELECT COUNT(*) FROM fruits WHERE id=?", v[0]) > 0) db.write(
                    "INSERT INTO fruit_reviews(id,product_id,author_name,stars,comment_text,state_name) VALUES(?,?,?,?,?,'Published')",
                    id(),
                    v[0],
                    v[1],
                    Integer.parseInt(v[2]),
                    v[3]
                );
            }
        }
    }

    void savePolicy(Map<String, Object> b) {
        lockPolicy();
        if (b.containsKey("defaultTemplateId")) {
            String template = field(b, "defaultTemplateId", 0, 42);
            if (!template.isEmpty()) db.one("SELECT id FROM stationery_templates WHERE id=?", template);
            db.write(
                "UPDATE stationery_templates SET is_default=CASE WHEN id=? THEN true ELSE false END",
                template
            );
        }
        String mode = val(b, "vendorMode"),
            shop = field(b, "singleShop", 0, 42),
            theme = val(b, "theme"),
            layout = val(b, "invoiceStyle");
        require(
            List.of("Single", "Multi").contains(mode) &&
                List.of("Orchard", "Berry", "Citrus").contains(theme) &&
                LAYOUTS.contains(layout),
            "Choose valid store and theme settings."
        );
        if (mode.equals("Single")) require(
            db.count("SELECT COUNT(*) FROM shops WHERE id=? AND active=true", shop) == 1,
            "Choose an active shop before switching to single-vendor mode."
        );
        var pct = amount(b.get("commissionPct"));
        require(pct.compareTo(BigDecimal.valueOf(100)) <= 0, "Commission cannot exceed 100%.");
        db.write(
            "UPDATE market_policy SET vendor_mode=?,single_shop=?,theme=?,accent=?,base_grams=?,step_grams=?,step_fee=?,commission_pct=?,invoice_style=?,invoice_footer=? WHERE id=1",
            mode,
            shop,
            theme,
            color(val(b, "accent")),
            num(b, "baseGrams", 1, 1000000),
            num(b, "stepGrams", 100, 1000000),
            num(b, "stepFee", 0, 10000),
            pct,
            layout,
            field(b, "invoiceFooter", 0, 300)
        );
    }

    List<Map<String, Object>> catalog(Map<String, Object> cfg) {
        var salesSince = today().minusDays(29);
        return db.rows(
            "SELECT f.*,s.name AS vendor_name,COALESCE(r.featured,false) AS featured,COALESCE(r.warn_at,20) AS warn_at,COALESCE(v.rating,0) AS rating,COALESCE(v.reviews,0) AS reviews,COALESCE(t.sold,0) AS trending FROM fruits f JOIN shops s ON s.id=f.vendor_id LEFT JOIN fruit_rules r ON r.product_id=f.id LEFT JOIN (SELECT product_id,AVG(stars) AS rating,COUNT(*) AS reviews FROM fruit_reviews WHERE state_name='Published' GROUP BY product_id) v ON v.product_id=f.id LEFT JOIN (SELECT l.product_id,SUM(l.quantity) AS sold FROM order_lines l JOIN market_orders o ON o.id=l.order_id LEFT JOIN trade_docs d ON d.order_id=o.id WHERE o.status='Delivered' AND COALESCE(d.issue_day,CAST(o.created_at AS DATE))>=? GROUP BY l.product_id)t ON t.product_id=f.id WHERE f.listed=true AND s.active=true AND (?='Multi' OR f.vendor_id=?) ORDER BY f.position_no,f.name",
            salesSince,
            cfg.get("vendorMode"),
            cfg.get("singleShop")
        );
    }
}
