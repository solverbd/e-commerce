package com.fruitpop.market;

import static com.fruitpop.market.Data.*;
import static org.springframework.http.HttpStatus.*;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class Orders {

    final Data db;

    final Studio studio;
    final Ledger ledger;
    final Documents docs;

    Orders(Data db, Studio studio, Ledger ledger, Documents docs) {
        this.studio = studio;
        this.ledger = ledger;
        this.docs = docs;
        this.db = db;
    }

    Map<String, Object> get(String id) {
        return db.one("SELECT * FROM market_orders WHERE id=?", id);
    }

    Map<String, Object> authorized(String id, String token) {
        var r = get(id);
        if (!StaffAccess.same(val(r, "receiptToken"), token)) throw new ResponseStatusException(
            NOT_FOUND,
            "Order not found."
        );
        return r;
    }

    Map<String, Object> receipt(Map<String, Object> r, boolean includeToken) {
        String id = val(r, "id");
        r.remove("requestKey");
        if (!includeToken) r.remove("receiptToken");
        r.put("items", db.rows("SELECT * FROM order_lines WHERE order_id=? ORDER BY name", id));
        var s = db.rows("SELECT provider,mode_name,status,reference_no FROM shipments WHERE order_id=?", id);
        r.put("shipment", s.isEmpty() ? null : s.get(0));
        var invoice = db.rows("SELECT id FROM trade_docs WHERE order_id=?", id);
        if (!invoice.isEmpty()) r.put("invoice", docs.detail(val(invoice.get(0), "id")));
        return r;
    }

    void event(String event, String id) {
        for (var c : List.of("analytics", "crm"))
            if (db.count("SELECT COUNT(*) FROM integrations WHERE code=? AND enabled=true", c) > 0) db.write(
                "INSERT INTO integration_events(id,provider,event_name,order_id,status,message,mode_name) SELECT ?,?,?,?,?,?,CASE WHEN live_mode THEN 'live' ELSE 'demo' END FROM integrations WHERE code=?",
                UUID.randomUUID().toString(),
                c,
                event,
                id,
                "Pending",
                "",
                c
            );
    }

    @Transactional
    Map<String, Object> place(Map<String, Object> b) {
        String key = field(b, "requestKey", 32, 64),
            phone = phone(b);
        require(key.matches("[a-zA-Z0-9-]+"), "Invalid checkout key.");
        // Linearize checkout against a model switch, before taking the catalog snapshot.
        var terms = studio.lockPolicy();
        var prev = db.rows("SELECT * FROM market_orders WHERE request_key=? AND phone=?", key, phone);
        if (!prev.isEmpty()) return receipt(prev.get(0), true);
        var cfg = studio.publicSettings();
        if (yes(cfg, "maintenance")) throw new ResponseStatusException(
            SERVICE_UNAVAILABLE,
            "Checkout is paused for maintenance. Please visit again soon."
        );
        String name = field(b, "name", 2, 90),
            address = field(b, "address", 8, 400),
            area = val(b, "area"),
            note = field(b, "note", 0, 400),
            pay = val(b, "paymentMethod");
        require(AREAS.contains(area), "Select a delivery area in Dhaka.");
        require(List.of("COD", "Online").contains(pay), "Choose a payment method.");
        var gateway = db.one("SELECT * FROM integrations WHERE code='sslcommerz'");
        boolean online = pay.equals("Online");
        require(
            !online || yes(gateway, "enabled"),
            "Online payment is unavailable. Choose cash on delivery."
        );
        String email = field(b, "email", 0, 120);
        if (online && yes(gateway, "liveMode")) require(
            email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"),
            "Enter a valid email for the gateway receipt."
        );
        require(
            b.get("items") instanceof List<?> &&
                !((List<?>) b.get("items")).isEmpty() &&
                ((List<?>) b.get("items")).size() <= 50,
            "Your basket must contain 1–50 items."
        );
        var wanted = new TreeMap<String, Integer>();
        for (Object raw : (List<?>) b.get("items")) {
            require(raw instanceof Map, "Invalid basket item.");
            @SuppressWarnings("unchecked")
            var line = (Map<String, Object>) raw;
            String pid = field(line, "productId", 1, 42);
            require(!wanted.containsKey(pid), "Duplicate basket item.");
            wanted.put(pid, num(line, "quantity", 1, 99));
        }
        int subtotal = 0;
        long grams = 0;
        var cost = java.math.BigDecimal.ZERO;
        var goods = new ArrayList<Map<String, Object>>();
        for (var e : wanted.entrySet()) {
            var p = db.one(
                "SELECT f.*,s.name AS vendor_name,s.active FROM fruits f JOIN shops s ON s.id=f.vendor_id WHERE f.id=? FOR UPDATE",
                e.getKey()
            );
            if (
                !Studio.eligible(cfg, p.get("vendorId")) ||
                !yes(p, "listed") ||
                !yes(p, "active") ||
                num(p, "stock", 0, 1000000) < e.getValue()
            ) throw new ResponseStatusException(
                CONFLICT,
                val(p, "name") + " is no longer available in that quantity."
            );
            subtotal = Math.addExact(subtotal, Math.multiplyExact(num(p, "price", 1, 100000), e.getValue()));
            grams += (long) (int) p.get("weightGrams") * e.getValue();
            var rules = db.rows("SELECT unit_cost FROM fruit_rules WHERE product_id=?", e.getKey());
            if (!rules.isEmpty()) cost = cost.add(
                Studio.amount(rules.get(0).get("unitCost")).multiply(
                    java.math.BigDecimal.valueOf(e.getValue())
                )
            );
            p.put("quantity", e.getValue());
            goods.add(p);
        }
        int fee = Studio.fee(cfg, Studio.amount(subtotal), grams);
        // The unique phone key keeps one customer profile without trusting a browser customer ID.
        db.write(
            "INSERT INTO customers(phone,name,address,area) VALUES(?,?,?,?) ON DUPLICATE KEY UPDATE name=?,address=?,area=?",
            phone,
            name,
            address,
            area,
            name,
            address,
            area
        );
        String id =
                "FP-" +
                UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT),
            token = StaffAccess.token();
        db.write(
            "INSERT INTO market_orders(id,receipt_token,request_key,customer_name,customer_email,phone,address,area,note,status,payment_method,payment_status,payment_mode,subtotal,delivery,total) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            id,
            token,
            key,
            name,
            email,
            phone,
            address,
            area,
            note,
            online ? "Awaiting payment" : "Placed",
            pay,
            online ? "Pending" : "Due on delivery",
            online ? (yes(gateway, "liveMode") ? "live" : "demo") : "cod",
            subtotal,
            fee,
            subtotal + fee
        );
        for (var p : goods) {
            db.write("UPDATE fruits SET stock=stock-? WHERE id=?", p.get("quantity"), p.get("id"));
            db.write(
                "INSERT INTO order_lines(order_id,product_id,vendor_id,name,vendor_name,price,quantity,unit,photo,weight_grams) VALUES(?,?,?,?,?,?,?,?,?,?)",
                id,
                p.get("id"),
                p.get("vendorId"),
                p.get("name"),
                p.get("vendorName"),
                p.get("price"),
                p.get("quantity"),
                p.get("unit"),
                p.get("photo"),
                p.get("weightGrams")
            );
        }
        db.write(
            "INSERT INTO sale_terms VALUES(?,?,?,?,?)",
            id,
            cfg.get("vendorMode"),
            terms.get("commissionPct"),
            grams,
            cost
        );
        event("order.created", id);
        return receipt(get(id), true);
    }

    @Transactional
    void paid(String id, String mode) {
        var r = db.one("SELECT * FROM market_orders WHERE id=? FOR UPDATE", id);
        require(mode.equals(r.get("paymentMode")), "Payment mode mismatch.");
        if ("Paid".equals(r.get("paymentStatus"))) return;
        require("Awaiting payment".equals(r.get("status")), "This payment reservation is no longer active.");
        db.write("UPDATE market_orders SET payment_status='Paid',status='Placed' WHERE id=?", id);
        ledger.deposit(id, r.get("total"));
        event("payment.received", id);
    }

    @Transactional
    void change(String id, String to) {
        var r = db.one("SELECT * FROM market_orders WHERE id=? FOR UPDATE", id);
        String from = val(r, "status");
        if (from.equals(to)) return;
        var allowed = Map.of(
            "Awaiting payment",
            List.of("Cancelled"),
            "Placed",
            List.of("Confirmed", "Cancelled"),
            "Confirmed",
            List.of("Packed", "Cancelled"),
            "Packed",
            List.of("Cancelled"),
            "Dispatched",
            List.of("Delivered")
        );
        require(
            allowed.getOrDefault(from, List.of()).contains(to),
            "This order cannot move from " + from + " to " + to + "."
        );
        if (to.equals("Cancelled")) {
            require(
                db.count("SELECT COUNT(*) FROM shipments WHERE order_id=?", id) == 0,
                "A shipment already exists; reconcile it with the courier first."
            );
            require(
                !("live".equals(r.get("paymentMode")) && "Paid".equals(r.get("paymentStatus"))),
                "A paid live order requires a verified gateway refund before cancellation."
            );
            for (var p : db.rows(
                "SELECT product_id,quantity FROM order_lines WHERE order_id=? ORDER BY product_id",
                id
            ))
                db.write("UPDATE fruits SET stock=stock+? WHERE id=?", p.get("quantity"), p.get("productId"));
            ledger.voidDeposit(id, r.get("total"));
            db.write("UPDATE market_orders SET payment_status='Voided' WHERE id=?", id);
        }
        if (to.equals("Packed")) db.write("UPDATE order_lines SET packed=true WHERE order_id=?", id);
        if (to.equals("Delivered") && "COD".equals(r.get("paymentMethod"))) db.write(
            "UPDATE market_orders SET payment_status='Collected' WHERE id=?",
            id
        );
        db.write("UPDATE market_orders SET status=? WHERE id=?", to, id);
        if (to.equals("Delivered")) {
            ledger.delivered(r);
            docs.forOrder(r);
        }
        event("order." + to.toLowerCase(Locale.ROOT), id);
    }
}
