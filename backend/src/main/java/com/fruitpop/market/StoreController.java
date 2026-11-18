package com.fruitpop.market;

import static com.fruitpop.market.Data.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class StoreController {

    final Data db;
    final StaffAccess access;
    final Orders orders;
    final Studio studio;
    final Connections ports;

    StoreController(Data db, StaffAccess access, Orders orders, Studio studio, Connections ports) {
        this.ports = ports;
        this.db = db;
        this.access = access;
        this.orders = orders;
        this.studio = studio;
    }

    @GetMapping("/vendor-directory")
    Object directory() {
        return db.rows("SELECT id,name FROM shops WHERE active=true ORDER BY name");
    }

    @GetMapping("/store")
    Map<String, Object> store() {
        var gateway = db.one("SELECT enabled,live_mode FROM integrations WHERE code='sslcommerz'");
        var cfg = studio.publicSettings();
        return Map.of(
            "products",
            studio.catalog(cfg),
            "vendors",
            db.rows(
                "SELECT id,name,location,bio,color,active FROM shops WHERE active=true AND (?='Multi' OR id=?) ORDER BY name",
                cfg.get("vendorMode"),
                cfg.get("singleShop")
            ),
            "settings",
            cfg,
            "onlinePayment",
            yes(gateway, "enabled") && (!yes(gateway, "liveMode") || ports.configured("sslcommerz")),
            "paymentEnvironment",
            yes(gateway, "liveMode") ? ports.routes.target("sslcommerz") : "demo",
            "paymentDemo",
            !yes(gateway, "liveMode"),
            "demo",
            access.demo,
            "areas",
            AREAS
        );
    }

    @GetMapping("/fruits/{id}/reviews")
    Object reviews(@PathVariable String id) {
        var f = db.one(
            "SELECT f.vendor_id FROM fruits f JOIN shops s ON s.id=f.vendor_id WHERE f.id=? AND f.listed=true AND s.active=true",
            id
        );
        require(Studio.eligible(studio.policy(), f.get("vendorId")), "Unavailable product.");
        return db.rows(
            "SELECT author_name,stars,comment_text,created_at,CASE WHEN order_id IS NULL THEN false ELSE true END AS verified FROM fruit_reviews WHERE product_id=? AND state_name='Published' ORDER BY created_at DESC LIMIT 100",
            id
        );
    }

    @PostMapping("/fruits/{id}/reviews")
    @org.springframework.transaction.annotation.Transactional
    Object review(@PathVariable String id, @RequestBody Map<String, Object> b, HttpServletRequest r) {
        access.limit(r, "review", 15);
        String oid = field(b, "orderId", 3, 30);
        orders.authorized(oid, val(b, "token"));
        db.one("SELECT id FROM market_orders WHERE id=? AND status='Delivered' FOR UPDATE", oid);
        require(
            db.count("SELECT COUNT(*) FROM order_lines WHERE order_id=? AND product_id=?", oid, id) == 1,
            "Only purchased fruit can be reviewed."
        );
        require(
            db.count("SELECT COUNT(*) FROM fruit_reviews WHERE order_id=? AND product_id=?", oid, id) == 0,
            "Already reviewed for this purchase."
        );
        db.write(
            "INSERT INTO fruit_reviews(id,product_id,order_id,author_name,stars,comment_text,state_name) VALUES(?,?,?,?,?,?,'Pending')",
            Studio.id(),
            id,
            oid,
            field(b, "author", 2, 60),
            num(b, "stars", 1, 5),
            field(b, "comment", 4, 700)
        );
        return Map.of("state", "Pending");
    }

    @PostMapping("/visits")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void view(HttpServletRequest r) {
        access.limit(r, "visit", 80);
        db.write(
            "INSERT INTO market_visits(visit_day,views) VALUES(CURRENT_DATE,1) ON DUPLICATE KEY UPDATE views=views+1"
        );
    }

    @PostMapping("/coupons/preview")
    Object preview(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        access.limit(r, "coupon", 25);
        return orders.preview(b);
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> place(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        access.limit(r, "checkout", 25);
        try {
            return orders.place(b);
        } catch (org.springframework.dao.DuplicateKeyException duplicate) {
            // A parallel retry can arrive after the first lookup but before the order commits.
            var existing = db.rows(
                "SELECT * FROM market_orders WHERE request_key=? AND phone=?",
                val(b, "requestKey"),
                phone(b)
            );
            if (!existing.isEmpty()) return orders.receipt(existing.get(0), true);
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Checkout key already used. Start a new checkout."
            );
        }
    }

    @PostMapping("/orders/track")
    Map<String, Object> track(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        access.limit(r, "track", 30);
        String id = field(b, "id", 3, 30).toUpperCase(Locale.ROOT);
        var rows = db.rows("SELECT * FROM market_orders WHERE id=?", id);
        if (
            rows.isEmpty() ||
            !(
                StaffAccess.same(val(rows.get(0), "receiptToken"), val(b, "token")) ||
                StaffAccess.same(
                    val(rows.get(0), "phone"),
                    val(b, "phone").replaceAll("[\\s()-]", "").replaceFirst("^\\+?88", "")
                )
            )
        ) throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "No matching order. Check the order number and mobile number."
        );
        return orders.receipt(rows.get(0), false);
    }

    @PostMapping("/orders/{id}/cancel-payment")
    Map<String, Object> cancel(@PathVariable("id") String id, @RequestBody Map<String, Object> b) {
        var o = orders.authorized(id, val(b, "token"));
        require(
            "Awaiting payment".equals(o.get("status")) && "demo".equals(o.get("paymentMode")),
            "Only a pending demo payment can be abandoned here."
        );
        orders.change(id, "Cancelled");
        return orders.receipt(orders.get(id), false);
    }

    @PostMapping("/staff/login")
    Map<String, Object> login(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        return access.login(b, r);
    }

    @PostMapping("/staff/logout")
    Map<String, Boolean> logout(HttpServletRequest r) {
        access.sessions.remove(access.key(r));
        return Map.of("ok", true);
    }
}
