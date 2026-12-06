package com.zeronotzeroit.zcommerce.catalog.repository;

import static com.zeronotzeroit.zcommerce.utility.Inputs.yes;

import com.zeronotzeroit.zcommerce.catalog.model.ProductDetails;
import com.zeronotzeroit.zcommerce.catalog.model.ProductRules;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import java.math.BigDecimal;
import org.springframework.stereotype.Repository;

/** Catalog writes continue using the original keys, constraints and stock locks (including legacy orders). */
@Repository
public class InventoryRepository {
    public record LockedProduct(String vendorId, int stock, boolean listed) {}
    private final MarketRepository db;

    public InventoryRepository(MarketRepository db) { this.db = db; }

    // Serialize shop-owner writes with a Single/Multi switch, not just the earlier HTTP session check.
    public void lockVendorMode() {
        db.one("SELECT id FROM market_policy WHERE id=1 AND vendor_mode='Multi' FOR SHARE");
    }
    public void requireShop(String vendor) { db.one("SELECT id FROM shops WHERE id=?", vendor); }

    public LockedProduct lock(String id) {
        var row = db.one("SELECT vendor_id,stock,listed FROM fruits WHERE id=? FOR UPDATE", id);
        return new LockedProduct((String) row.get("vendorId"), (int) row.get("stock"), yes(row, "listed"));
    }

    public void archive(String id) { db.write("UPDATE fruits SET listed=false WHERE id=?", id); }

    public ProductRules rules(String id) {
        var rows = db.rows("SELECT featured,warn_at,unit_cost FROM fruit_rules WHERE product_id=?", id);
        if (rows.isEmpty()) return ProductRules.DEFAULTS;
        var row = rows.get(0);
        return new ProductRules(yes(row, "featured"), (int) row.get("warnAt"), (BigDecimal) row.get("unitCost"));
    }

    public void insert(String id, ProductDetails p) {
        int position = db.count("SELECT COALESCE(MAX(position_no),0)+1 FROM fruits");
        db.write("""
            INSERT INTO fruits(id,vendor_id,name,category,price,unit,stock,badge,photo,color,description,listed,weight_grams,position_no)
            VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """, id, p.vendorId(), p.name(), p.category(), p.price(), p.unit(), p.stock(), p.badge(), p.photo(),
            p.color(), p.description(), p.listed(), p.weightGrams(), position);
    }

    public void update(String id, ProductDetails p) {
        db.write("""
            UPDATE fruits SET vendor_id=?,name=?,category=?,price=?,unit=?,stock=?,badge=?,photo=?,color=?,description=?,listed=?,weight_grams=?
            WHERE id=?
            """, p.vendorId(), p.name(), p.category(), p.price(), p.unit(), p.stock(), p.badge(), p.photo(),
            p.color(), p.description(), p.listed(), p.weightGrams(), id);
    }

    public void saveRules(String id, ProductRules rules) {
        db.write("""
            INSERT INTO fruit_rules(product_id,featured,warn_at,unit_cost) VALUES(?,?,?,?)
            ON DUPLICATE KEY UPDATE featured=?,warn_at=?,unit_cost=?
            """, id, rules.featured(), rules.warnAt(), rules.unitCost(), rules.featured(), rules.warnAt(), rules.unitCost());
    }
}
