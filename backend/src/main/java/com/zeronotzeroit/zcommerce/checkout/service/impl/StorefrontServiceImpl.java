package com.zeronotzeroit.zcommerce.checkout.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;

import com.zeronotzeroit.zcommerce.authentication.Credentials;
import com.zeronotzeroit.zcommerce.checkout.service.StorefrontService;
import com.zeronotzeroit.zcommerce.integrations.Connections;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import com.zeronotzeroit.zcommerce.studio.service.impl.Studio;
import com.zeronotzeroit.zcommerce.utility.MarketRules;
import com.zeronotzeroit.zcommerce.utility.RequestLimiter;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class StorefrontServiceImpl implements StorefrontService {

    final MarketRepository db;
    private final RequestLimiter limiter;
    private final boolean demo;
    final Orders orders;
    final Studio studio;
    final Connections ports;

    StorefrontServiceImpl(MarketRepository db, RequestLimiter limiter, @Value("${app.demo}") boolean demo,
                          Orders orders, Studio studio, Connections ports) {
        this.ports = ports;
        this.db = db;
        this.limiter = limiter;
        this.demo = demo;
        this.orders = orders;
        this.studio = studio;
    }

    @Override
    public Object directory() {
        return db.rows("SELECT id,name FROM shops WHERE active=true AND EXISTS (SELECT 1 FROM market_policy WHERE id=1 AND vendor_mode='Multi') ORDER BY name");
    }

    @Override
    public Map<String, Object> store() {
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
            yes(gateway, "liveMode") ? ports.routes().target("sslcommerz") : "demo",
            "paymentDemo",
            !yes(gateway, "liveMode"),
            "demo",
            demo,
            "areas",
            AREAS
        );
    }

    @Override
    public Object reviews(String id) {
        var f = db.one(
            "SELECT f.vendor_id FROM fruits f JOIN shops s ON s.id=f.vendor_id WHERE f.id=? AND f.listed=true AND s.active=true",
            id
        );
        require(MarketRules.eligible(studio.policy(), f.get("vendorId")), "Unavailable product.");
        return db.rows(
            "SELECT author_name,stars,comment_text,created_at,CASE WHEN order_id IS NULL THEN false ELSE true END AS verified FROM fruit_reviews WHERE product_id=? AND state_name='Published' ORDER BY created_at DESC LIMIT 100",
            id
        );
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public Object review(String id, Map<String, Object> b, String clientAddress) {
        limiter.limit(clientAddress, "review", 15);
        String oid = field(b, "orderId", 3, 30);
        orders.authorized(oid, val(b, "token"));
        db.one("SELECT id FROM market_orders WHERE id=? AND status='Delivered' FOR UPDATE", oid);
        require(
            db.count("SELECT COUNT(*) FROM order_lines WHERE order_id=? AND product_id=?", oid, id) == 1,
            "Only a purchased product can be reviewed."
        );
        require(
            db.count("SELECT COUNT(*) FROM fruit_reviews WHERE order_id=? AND product_id=?", oid, id) == 0,
            "Already reviewed for this purchase."
        );
        db.write(
            "INSERT INTO fruit_reviews(id,product_id,order_id,author_name,stars,comment_text,state_name) VALUES(?,?,?,?,?,?,'Pending')",
            MarketRules.id(),
            id,
            oid,
            field(b, "author", 2, 60),
            num(b, "stars", 1, 5),
            field(b, "comment", 4, 700)
        );
        return Map.of("state", "Pending");
    }

    @Override
    public void view(String clientAddress) {
        limiter.limit(clientAddress, "visit", 80);
        db.write(
            "INSERT INTO market_visits(visit_day,views) VALUES(CURRENT_DATE,1) ON DUPLICATE KEY UPDATE views=views+1"
        );
    }

    @Override
    public Object preview(Map<String, Object> b, String clientAddress) {
        limiter.limit(clientAddress, "coupon", 25);
        return orders.preview(b);
    }

    @Override
    public Map<String, Object> place(Map<String, Object> b, String clientAddress, String buyerId) {
        limiter.limit(clientAddress, "checkout", 25);
        try {
            return orders.place(b,buyerId);
        } catch (org.springframework.dao.DuplicateKeyException duplicate) {
            // A parallel retry can arrive after the first lookup but before the order commits.
            var existing = orders.checkoutReceipt(val(b, "requestKey"), phone(b), buyerId);
            if (existing.isPresent()) return existing.get();
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Checkout key already used. Start a new checkout."
            );
        }
    }

    @Override
    public Map<String, Object> track(Map<String, Object> b, String clientAddress) {
        limiter.limit(clientAddress, "track", 30);
        String id = field(b, "id", 3, 30).toUpperCase(Locale.ROOT);
        var rows = db.rows("SELECT * FROM market_orders WHERE id=?", id);
        if (
            rows.isEmpty() ||
            !(
                Credentials.same(val(rows.get(0), "receiptToken"), val(b, "token")) ||
                db.count("SELECT COUNT(*) FROM buyer_orders WHERE order_id=?",id)==0 && Credentials.same(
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

    @Override
    public Map<String, Object> cancel(String id, Map<String, Object> b) {
        var o = orders.authorized(id, val(b, "token"));
        require(
            "Awaiting payment".equals(o.get("status")) && "demo".equals(o.get("paymentMode")),
            "Only a pending demo payment can be abandoned here."
        );
        orders.change(id, "Cancelled");
        return orders.receipt(orders.get(id), false);
    }
}
