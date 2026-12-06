package com.zeronotzeroit.zcommerce.workspace.service.impl;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import com.zeronotzeroit.zcommerce.utility.MarketRules;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;

/** Seven Dhaka business days; same revenue definition and ownership boundary as the overview totals. */
@Service
class SalesPulse {

    private final MarketRepository db;

    SalesPulse(MarketRepository db) {
        this.db = db;
    }

    List<Map<String, Object>> week(StaffPrincipal actor) {
        actor.require("overview");
        LocalDate end = MarketRules.today(),
            start = end.minusDays(6);
        String amount = actor.admin() ? "o.total" : "l.price*l.quantity";
        String join = actor.admin() ? "" : " JOIN order_lines l ON l.order_id=o.id";
        var args = new ArrayList<Object>();
        args.add(Timestamp.from(start.atStartOfDay(MarketRules.ZONE).toInstant()));
        args.add(Timestamp.from(end.plusDays(1).atStartOfDay(MarketRules.ZONE).toInstant()));
        if (!actor.admin()) args.add(actor.vendor());
        var rows = db.rows(
            "SELECT FLOOR((UNIX_TIMESTAMP(o.created_at)+21600)/86400) AS sale_day,COUNT(DISTINCT o.id) AS orders," +
                "SUM(CASE WHEN o.status NOT IN ('Awaiting payment','Cancelled') THEN " +
                amount +
                " ELSE 0 END) AS amount FROM market_orders o" +
                join +
                " WHERE o.created_at>=? AND o.created_at<?" +
                (actor.admin() ? "" : " AND l.vendor_id=?") +
                " GROUP BY sale_day",
            args.toArray()
        );
        var days = new TreeMap<String, Map<String, Object>>();
        for (int d = 0; d < 7; d++) {
            String date = start.plusDays(d).toString();
            days.put(date, Map.of("day", date, "orders", 0, "amount", 0));
        }
        for (var row : rows) {
            String date = LocalDate.ofEpochDay(((Number) row.get("saleDay")).longValue()).toString();
            if (days.containsKey(date)) days.put(
                date,
                Map.of("day", date, "orders", row.get("orders"), "amount", row.get("amount"))
            );
        }
        return List.copyOf(days.values());
    }
}
