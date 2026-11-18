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

    StoreController(Data db, StaffAccess access, Orders orders) {
        this.db = db;
        this.access = access;
        this.orders = orders;
    }

    @GetMapping("/store")
    Map<String, Object> store() {
        var gateway = db.one("SELECT enabled,live_mode FROM integrations WHERE code='sslcommerz'");
        return Map.of(
            "products",
            db.rows(
                "SELECT f.*,s.name AS vendor_name FROM fruits f JOIN shops s ON s.id=f.vendor_id WHERE f.listed=true AND s.active=true ORDER BY f.position_no,f.name"
            ),
            "vendors",
            db.rows("SELECT id,name,location,bio,color,active FROM shops WHERE active=true ORDER BY name"),
            "settings",
            db.settings(),
            "onlinePayment",
            yes(gateway, "enabled"),
            "paymentDemo",
            !yes(gateway, "liveMode"),
            "demo",
            access.demo,
            "areas",
            AREAS
        );
    }

    @PostMapping("/visits")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void view(HttpServletRequest r) {
        access.limit(r, "visit", 80);
        db.write(
            "INSERT INTO market_visits(visit_day,views) VALUES(CURRENT_DATE,1) ON DUPLICATE KEY UPDATE views=views+1"
        );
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
