package com.zeronotzeroit.zcommerce.studio.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;
import static com.zeronotzeroit.zcommerce.utility.MarketRules.*;

import com.zeronotzeroit.zcommerce.catalog.repository.CatalogRepository;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import java.math.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class Studio {

    final MarketRepository db;

    private final CatalogRepository catalog;

    Studio(MarketRepository db, CatalogRepository catalog) {
        this.catalog = catalog;
        this.db = db;
    }

    public Map<String, Object> lockPolicy() {
        return db.one("SELECT * FROM market_policy WHERE id=1 FOR UPDATE");
    }

    public Map<String, Object> policy() {
        return db.one("SELECT * FROM market_policy WHERE id=1");
    }

    public Map<String, Object> publicSettings() {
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

    public void seed(boolean demo) {
        // Additive chart upgrade, including stores whose policy already exists.
        db.write(
            "INSERT INTO gl_accounts(code,name,kind) VALUES('5300','Customer coupon discounts','Expense') ON DUPLICATE KEY UPDATE code=code"
        );
        if (db.count("SELECT COUNT(*) FROM market_policy") != 0) return;
        db.write(
            "INSERT INTO market_policy VALUES(1,'Multi','','Orchard','#245743',3000,1000,20,10,'Harvest','Thank you for shopping with us.',false,24,7,NULL)"
        );
        String[][] accounts = {
            { "1000", "Cash on hand", "Asset" },
            { "1010", "Bank & gateway clearing", "Asset" },
            { "1100", "Accounts receivable", "Asset" },
            { "1200", "Product inventory", "Asset" },
            { "2000", "Vendor payables", "Liability" },
            { "2100", "Customer advances", "Liability" },
            { "2200", "Other payables", "Liability" },
            { "3000", "Owner capital / opening equity", "Equity" },
            { "4000", "Product sales", "Income" },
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

    public boolean savePolicy(Map<String, Object> b) {
        var old = lockPolicy();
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
        return !mode.equals(old.get("vendorMode"));
    }

    public List<Map<String, Object>> catalog(Map<String, Object> cfg) {
        return catalog.visible(cfg);
    }
}
