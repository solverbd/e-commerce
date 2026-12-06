package com.zeronotzeroit.zcommerce.workspace.repository;

import com.zeronotzeroit.zcommerce.model.PageQuery;
import com.zeronotzeroit.zcommerce.model.PageResult;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import java.util.*;
import org.springframework.stereotype.Repository;

@Repository
public class WorkspaceListsRepository {
    private final MarketRepository db;
    public WorkspaceListsRepository(MarketRepository db) { this.db = db; }

    // Null shop is the all-shops scope, selected only by the authenticated service, never a client parameter.
    public PageResult<Map<String, Object>> orders(String vendor, String query, String status, PageQuery page) {
        boolean admin = vendor == null;
        String scope = admin
            ? "WHERE 1=1 "
            : "WHERE EXISTS (SELECT 1 FROM order_lines l WHERE l.order_id=o.id AND l.vendor_id=?) ";
        var orderArgs = new ArrayList<Object>();
        if (!admin) orderArgs.add(vendor);
        String filter = scope;
        if (!query.isEmpty()) {
            filter += "AND LOWER(CONCAT(o.id,' ',o.customer_name,' ',o.phone)) LIKE ? ";
            orderArgs.add("%" + query.toLowerCase(Locale.ROOT) + "%");
        }
        if (!status.isEmpty() && !status.equals("All")) {
            filter += "AND o.status=? ";
            orderArgs.add(status);
        }
        long totalOrders = db.total("SELECT COUNT(*) FROM market_orders o " + filter, orderArgs.toArray());
        var sales = db.limited(
            "SELECT o.id,o.customer_name,o.phone,o.address,o.area,o.note,o.status,o.payment_method,o.payment_status,o.payment_mode,o.subtotal,o.delivery,o.subtotal+o.delivery-o.total AS discount,o.total,o.created_at FROM market_orders o " +
                filter +
                "ORDER BY o.created_at DESC,o.id DESC",
            orderArgs, page
        );
        if (!sales.isEmpty()) {
            String placeholders = String.join(",", Collections.nCopies(sales.size(), "?"));
            var ids = sales
                .stream()
                .map(o -> o.get("id"))
                .toList();
            var lineArgs = new ArrayList<Object>(ids);
            if (!admin) lineArgs.add(vendor);
            var lines = db.rows(
                "SELECT * FROM order_lines WHERE order_id IN (" +
                    placeholders +
                    ")" +
                    (admin ? "" : " AND vendor_id=?"),
                lineArgs.toArray()
            );
            var shipments = db.rows(
                "SELECT * FROM shipments WHERE order_id IN (" + placeholders + ")",
                ids.toArray()
            );
            Map<Object, List<Map<String, Object>>> grouped = new HashMap<>();
            lines.forEach(l -> grouped.computeIfAbsent(l.get("orderId"), k -> new ArrayList<>()).add(l));
            Map<Object, Object> byOrder = new HashMap<>();
            shipments.forEach(sh -> byOrder.put(sh.get("orderId"), sh));
            for (var o : sales) {
                var items = grouped.getOrDefault(o.get("id"), List.of());
                o.put("items", items);
                o.put("shipment", byOrder.get(o.get("id")));
                if (!admin) {
                    int total = items
                        .stream()
                        .mapToInt(l -> (int) l.get("price") * (int) l.get("quantity"))
                        .sum();
                    o.put("total", total);
                    o.put("subtotal", total);
                    o.remove("delivery");
                    o.remove("discount");
                }
            }
        }
        return PageResult.of(sales, page, totalOrders);
    }

    public PageResult<Map<String, Object>> customers(String query, PageQuery page) {
        String filter = query.isEmpty() ? "" : "WHERE LOWER(CONCAT(c.name,' ',c.phone,' ',c.area)) LIKE ? ";
        List<String> args = query.isEmpty() ? List.of() : List.of("%" + query.toLowerCase(Locale.ROOT) + "%");
        return db.page("SELECT COUNT(*) FROM customers c " + filter,
            "SELECT c.*,COUNT(o.id) AS order_count,COALESCE(SUM(CASE WHEN o.status NOT IN ('Cancelled','Awaiting payment') THEN o.total ELSE 0 END),0) AS spent,MAX(o.created_at) AS last_order FROM customers c LEFT JOIN market_orders o ON o.phone=c.phone " + filter +
            "GROUP BY c.phone,c.name,c.address,c.area ORDER BY last_order DESC,c.phone", args, page);
    }
}
