package com.zeronotzeroit.zcommerce.workspace.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;

import com.zeronotzeroit.zcommerce.checkout.service.impl.Orders;
import com.zeronotzeroit.zcommerce.integrations.Connections;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import java.time.*;
import java.util.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class Fulfillment {

    final MarketRepository db;
    final Orders orders;
    final Connections ports;
    final TransactionTemplate tx;

    Fulfillment(MarketRepository db, Orders orders, Connections ports, TransactionTemplate tx) {
        this.db = db;
        this.orders = orders;
        this.ports = ports;
        this.tx = tx;
    }

    Map<String, Object> dispatch(String id, String provider) {
        require(COURIERS.contains(provider), "Invalid courier.");
        // Commit a unique reservation before making a remote call: never blindly retry an uncertain booking.
        var job = tx.execute(s -> {
            var o = db.one("SELECT * FROM market_orders WHERE id=? FOR UPDATE", id);
            require(
                List.of("Confirmed", "Packed").contains(val(o, "status")),
                "Confirm the order before dispatch."
            );
            require(
                db.count("SELECT COUNT(*) FROM shipments WHERE order_id=?", id) == 0,
                "A booking already exists for this order."
            );
            var c = db.one("SELECT * FROM integrations WHERE code=?", provider);
            require(yes(c, "enabled"), "This courier is disabled.");
            boolean live = yes(c, "liveMode");
            if (live) {
                ports.ready(provider);
                ports.routes().checkShipment(provider, val(o, "paymentMode"));
            }
            db.write(
                "INSERT INTO shipments(order_id,provider,mode_name,status,reference_no,message) VALUES(?,?,?,?,?,?)",
                id,
                provider,
                live ? ports.routes().target(provider) : "demo",
                "Booking",
                "",
                ""
            );
            return Map.of("live", live, "order", o);
        });
        boolean live = (boolean) job.get("live");
        String ref;
        try {
            @SuppressWarnings("unchecked")
            var order = (Map<String, Object>) job.get("order");
            ref = live
                ? ports.book(provider, order, db.rows("SELECT * FROM order_lines WHERE order_id=?", id))
                : "DEMO-" + provider.substring(0, 2).toUpperCase(Locale.ROOT) + "-" + id.substring(3);
        } catch (Exception e) {
            db.write(
                "UPDATE shipments SET status='Needs review',message='Check the courier portal before reconciling this booking.' WHERE order_id=?",
                id
            );
            throw bad(
                "Courier booking needs review. Check the provider portal; no automatic retry will be made."
            );
        }
        complete(id, ref, live ? "Reference returned by provider" : "Local simulation");
        return db.one("SELECT * FROM shipments WHERE order_id=?", id);
    }

    void complete(String id, String ref, String message) {
        tx.executeWithoutResult(s -> {
            db.write(
                "UPDATE shipments SET status='Booked',reference_no=?,message=? WHERE order_id=?",
                ref,
                message,
                id
            );
            db.write("UPDATE market_orders SET status='Dispatched' WHERE id=?", id);
            orders.event("order.dispatched", id);
        });
    }

    @Scheduled(fixedDelay = 20000, initialDelay = 20000)
    public void jobs() {
        var stale = java.sql.Timestamp.from(Instant.now().minusSeconds(600));
        db.write(
            "UPDATE shipments SET status='Needs review',message='Interrupted booking. Verify with the courier before retrying.' WHERE status='Booking' AND created_at<?",
            stale
        );
        db.write(
            "UPDATE integration_events SET status='Failed',message='Interrupted delivery. Check destination before retrying.' WHERE status='Sending' AND created_at<?",
            stale
        );
        var cfg = db.settings();
        if (yes(cfg, "autoDispatch") && !yes(cfg, "maintenance")) for (var o : db.rows(
            "SELECT o.id FROM market_orders o LEFT JOIN shipments s ON s.order_id=o.id WHERE o.status IN ('Confirmed','Packed') AND s.order_id IS NULL ORDER BY o.created_at LIMIT 5"
        )) {
            try {
                dispatch(val(o, "id"), val(cfg, "preferredCourier"));
            } catch (RuntimeException ignored) {
                /* User-visible shipment and configuration status. */
            }
        }
        for (var e : db.rows(
            "SELECT * FROM integration_events WHERE status='Pending' ORDER BY created_at LIMIT 20"
        )) {
            String id = val(e, "id"),
                p = val(e, "provider");
            if (
                db.write(
                    "UPDATE integration_events SET status='Sending' WHERE id=? AND status='Pending'",
                    id
                ) != 1
            ) continue;
            try {
                var c = db.one("SELECT * FROM integrations WHERE code=?", p);
                String status = "Skipped";
                if (yes(c, "enabled")) {
                    if ("live".equals(e.get("modeName")) && yes(c, "liveMode")) {
                        var o = orders.get(val(e, "orderId"));
                        var payload = new LinkedHashMap<String, Object>();
                        payload.put("id", id);
                        payload.put("event", e.get("eventName"));
                        payload.put("orderId", o.get("id"));
                        payload.put("total", o.get("total"));
                        payload.put("currency", "BDT");
                        if (p.equals("crm")) {
                            payload.put("name", o.get("customerName"));
                            payload.put("phone", o.get("phone"));
                        }
                        ports.webhook(p, payload);
                        status = "Sent";
                    } else status = "demo".equals(e.get("modeName")) ? "Simulated" : "Skipped";
                }
                db.write("UPDATE integration_events SET status=?,message='' WHERE id=?", status, id);
            } catch (Exception ex) {
                db.write(
                    "UPDATE integration_events SET status='Failed',message='Check the destination and server credentials.' WHERE id=?",
                    id
                );
            }
        }
        var cutoff = java.sql.Timestamp.from(Instant.now().minusSeconds(1800));
        for (var o : db.rows(
            "SELECT id FROM market_orders WHERE status='Awaiting payment' AND payment_mode='demo' AND created_at<? LIMIT 25",
            cutoff
        )) {
            try {
                orders.change(val(o, "id"), "Cancelled");
            } catch (RuntimeException ignored) {
                /* Payment may have completed concurrently. */
            }
        }
    }
}
