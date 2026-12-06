package com.zeronotzeroit.zcommerce.checkout.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;
import static com.zeronotzeroit.zcommerce.utility.MarketRules.*;

import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Coupons {

    private static final java.security.SecureRandom RANDOM = new java.security.SecureRandom();
    final MarketRepository db;

    Coupons(MarketRepository db) {
        this.db = db;
    }

    // A delivery mobile is not proof of identity. Require the private unpredictable code as well.
    // Never return it (or any eligible-coupon list) from storefront/order/receipt endpoints.
    public List<Map<String, Object>> assigned(String mobile) {
        return db.rows("SELECT * FROM customer_coupons WHERE phone=? ORDER BY created_at DESC,id", mobile);
    }

    @Transactional
    public Map<String, Object> issue(String mobile, Map<String, Object> b) {
        db.one("SELECT phone FROM customers WHERE phone=?", mobile);
        String kind = val(b, "kind");
        require(List.of("Fixed", "Percent").contains(kind), "Choose a fixed or percentage discount.");
        int value = num(b, "faceValue", 1, kind.equals("Percent") ? 100 : 1000000);
        int min = num(b, "minSubtotal", 0, 1000000),
            cap = num(b, "maxDiscount", 0, 1000000);
        require(kind.equals("Percent") || cap == 0, "A maximum discount is only needed for percentages.");
        var start = day(val(b, "startsOn"));
        var end = day(val(b, "endsOn"));
        require(!end.isBefore(start) && !end.isBefore(today()), "Choose a valid coupon date range.");
        String id = id();
        byte[] secret = new byte[10];
        RANDOM.nextBytes(secret);
        String code = "ZC-" + HexFormat.of().withUpperCase().formatHex(secret);
        db.write(
            "INSERT INTO customer_coupons(id,phone,redeem_code,kind,face_value,min_subtotal,max_discount,starts_on,ends_on,use_limit) VALUES(?,?,?,?,?,?,?,?,?,?)",
            id,
            mobile,
            code,
            kind,
            value,
            min,
            cap,
            start,
            end,
            num(b, "useLimit", 1, 1000)
        );
        return Map.of("id", id, "redeemCode", code);
    }

    public void setEnabled(String id, Map<String, Object> b) {
        require(b.get("enabled") instanceof Boolean, "Choose enabled or disabled.");
        db.one("SELECT id FROM customer_coupons WHERE id=?", id);
        db.write("UPDATE customer_coupons SET enabled=? WHERE id=?", yes(b, "enabled"), id);
    }

    record Offer(String couponId, int discount) {}

    Offer offer(String rawCode, String mobile, int subtotal, boolean reserve) {
        if (rawCode.isEmpty()) return new Offer(null, 0);
        String unavailable = "This coupon is not available for this mobile number or basket.";
        require(rawCode.length() <= 40, unavailable);
        var rows = db.rows(
            "SELECT * FROM customer_coupons WHERE redeem_code=? AND phone=?" + (reserve ? " FOR UPDATE" : ""),
            rawCode.toUpperCase(Locale.ROOT),
            mobile
        );
        require(!rows.isEmpty(), unavailable);
        var c = rows.get(0);
        var now = today();
        require(
            yes(c, "enabled") &&
                !now.isBefore(day(val(c, "startsOn"))) &&
                !now.isAfter(day(val(c, "endsOn"))) &&
                (int) c.get("usedCount") < (int) c.get("useLimit") &&
                subtotal >= (int) c.get("minSubtotal"),
            unavailable
        );
        int discount = (int) c.get("faceValue");
        if ("Percent".equals(c.get("kind"))) {
            discount = (int) (((long) subtotal * discount) / 100); // Whole BDT, round down once per basket.
            int cap = (int) c.get("maxDiscount");
            if (cap > 0) discount = Math.min(discount, cap);
        }
        require(discount > 0, unavailable);
        return new Offer(val(c, "id"), Math.min(discount, subtotal));
    }

    // Called only in the checkout transaction, after the coupon row is locked; any later failure rolls back both writes.
    void redeem(Offer offer, String order) {
        if (offer.couponId() == null) return;
        require(
            db.write(
                "UPDATE customer_coupons SET used_count=used_count+1 WHERE id=? AND used_count<use_limit",
                offer.couponId()
            ) == 1,
            "Coupon use limit reached."
        );
        db.write(
            "INSERT INTO coupon_redemptions(order_id,coupon_id,discount_amount) VALUES(?,?,?)",
            order,
            offer.couponId(),
            offer.discount()
        );
    }

    void release(String order) {
        // Orders.change holds the order lock and enters Cancelled once. Keep the monetary snapshot for audit.
        db.write(
            "UPDATE customer_coupons SET used_count=used_count-1 WHERE id=(SELECT coupon_id FROM coupon_redemptions WHERE order_id=?)",
            order
        );
    }
}
