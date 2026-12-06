package com.zeronotzeroit.zcommerce.catalog.repository;

import static com.zeronotzeroit.zcommerce.utility.MarketRules.today;

import com.zeronotzeroit.zcommerce.model.PageQuery;
import com.zeronotzeroit.zcommerce.model.PageResult;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import java.util.*;
import org.springframework.stereotype.Repository;

@Repository
public class CatalogRepository {
    private final MarketRepository db;
    public CatalogRepository(MarketRepository db) { this.db = db; }

    private static final String PUBLIC_FROM = " FROM fruits f JOIN shops s ON s.id=f.vendor_id ";
    private static final String VISIBLE = " WHERE f.listed=true AND s.active=true AND (?='Multi' OR f.vendor_id=?)";
    private static final String CATALOG = """
        SELECT f.*,s.name AS vendor_name,COALESCE(r.featured,false) AS featured,COALESCE(r.warn_at,20) AS warn_at,
               COALESCE(v.rating,0) AS rating,COALESCE(v.reviews,0) AS reviews,COALESCE(t.sold,0) AS trending
        """ + PUBLIC_FROM + """
        LEFT JOIN fruit_rules r ON r.product_id=f.id
        LEFT JOIN (SELECT product_id,AVG(stars) AS rating,COUNT(*) AS reviews FROM fruit_reviews
                   WHERE state_name='Published' GROUP BY product_id) v ON v.product_id=f.id
        LEFT JOIN (SELECT l.product_id,SUM(l.quantity) AS sold FROM order_lines l JOIN market_orders o ON o.id=l.order_id
                   LEFT JOIN trade_docs d ON d.order_id=o.id WHERE o.status='Delivered'
                   AND COALESCE(d.issue_day,CAST(o.created_at AS DATE))>=? GROUP BY l.product_id) t ON t.product_id=f.id
        """ + VISIBLE;
    private static final String PRODUCT_ORDER = " ORDER BY f.position_no,f.name,f.id";
    private static final String INVENTORY = "SELECT f.*,s.name AS vendor_name,COALESCE(fr.featured,false) AS featured,COALESCE(fr.warn_at,20) AS warn_at,COALESCE(fr.unit_cost,0) AS unit_cost";
    private static final String STOCK_FROM = PUBLIC_FROM + "LEFT JOIN fruit_rules fr ON fr.product_id=f.id WHERE 1=1";
    private static final String SHOPS = "SELECT id,name,location,bio,color,active";

    public List<Map<String, Object>> visible(Map<String, Object> policy) {
        return db.rows(CATALOG + PRODUCT_ORDER, today().minusDays(29), policy.get("vendorMode"), policy.get("singleShop"));
    }

    public PageResult<Map<String, Object>> visible(Map<String, Object> policy, String query, String category, PageQuery page) {
        var args = new ArrayList<>(List.of(policy.get("vendorMode"), policy.get("singleShop")));
        String filter = search("CONCAT(f.name,' ',f.category,' ',s.name)", query, args);
        if (!category.isEmpty()) { filter += " AND f.category=?"; args.add(category); }
        long total = db.total("SELECT COUNT(*)" + PUBLIC_FROM + VISIBLE + filter, args.toArray());
        args.add(0, today().minusDays(29));
        return PageResult.of(db.limited(CATALOG + filter + PRODUCT_ORDER, args, page), page, total);
    }

    public Map<String,Object> stockSummary(String shop) {
        var args = shop == null ? new Object[0] : new Object[]{shop};
        var result = db.one("SELECT COUNT(CASE WHEN listed=true THEN 1 END) AS listed,COALESCE(SUM(stock),0) AS units FROM fruits"
            + (shop == null ? "" : " WHERE vendor_id=?"),args);
        result.put("shops", db.count("SELECT COUNT(*) FROM shops WHERE active=true" + (shop == null ? "" : " AND id=?"),args));
        return result;
    }

    public PageResult<Map<String,Object>> sellable(Map<String,Object> policy,String shop,PageQuery page) {
        var args = new ArrayList<>(List.of(policy.get("vendorMode"),policy.get("singleShop")));
        if (shop != null) args.add(shop);
        String from = PUBLIC_FROM + VISIBLE + (shop == null ? "" : " AND f.vendor_id=?");
        return db.page("SELECT COUNT(*)" + from,"SELECT f.*,s.name AS vendor_name" + from + PRODUCT_ORDER,args,page);
    }

    public Map<String, Object> inventoryItem(String id, String shop) {
        return db.one(INVENTORY + STOCK_FROM + " AND f.id=?" + (shop == null ? "" : " AND f.vendor_id=?"),
            shop == null ? new Object[]{id} : new Object[]{id, shop});
    }

    public PageResult<Map<String, Object>> inventory(String shop, String query, String status, PageQuery page) {
        var args = new ArrayList<Object>();
        if (shop != null) args.add(shop);
        String condition = switch (status) {
            case "", "All" -> "";
            case "Listed" -> " AND f.listed=true";
            case "Hidden" -> " AND f.listed=false";
            case "Low stock" -> " AND f.stock<=COALESCE(fr.warn_at,20)";
            default -> throw com.zeronotzeroit.zcommerce.utility.Inputs.bad("Invalid inventory filter.");
        };
        String from = STOCK_FROM + (shop == null ? "" : " AND f.vendor_id=?") + condition
            + search("CONCAT(f.name,' ',f.category,' ',s.name)", query, args);
        String orderBy = "Low stock".equals(status) ? " ORDER BY f.stock,f.name,f.id" : PRODUCT_ORDER;
        return db.page("SELECT COUNT(*)" + from, INVENTORY + from + orderBy, args, page);
    }

    public PageResult<Map<String, Object>> shops(String shop, String query, PageQuery page) {
        var args = new ArrayList<Object>();
        if (shop != null) args.add(shop);
        String from = " FROM shops WHERE 1=1" + (shop == null ? "" : " AND id=?") + search("name", query, args);
        return db.page("SELECT COUNT(*)" + from, SHOPS + from + " ORDER BY name,id", args, page);
    }

    private static String search(String column, String query, List<Object> args) {
        if (query.isEmpty()) return "";
        args.add("%" + query.toLowerCase(Locale.ROOT) + "%");
        return " AND LOWER(" + column + ") LIKE ?";
    }
}
