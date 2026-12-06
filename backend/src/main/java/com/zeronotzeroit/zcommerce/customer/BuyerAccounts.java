package com.zeronotzeroit.zcommerce.customer;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;
import static com.zeronotzeroit.zcommerce.utility.MarketRules.email;

import com.zeronotzeroit.zcommerce.authentication.Credentials;
import com.zeronotzeroit.zcommerce.checkout.service.impl.Orders;
import com.zeronotzeroit.zcommerce.model.*;
import com.zeronotzeroit.zcommerce.notifications.CommerceEvents;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import com.zeronotzeroit.zcommerce.utility.RequestLimiter;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class BuyerAccounts {

    private final MarketRepository db;
    private final Orders orders;
    private final CommerceEvents notices;
    private final BuyerSessions sessions;
    private final RequestLimiter limiter;
    private final String dummyHash = Credentials.hash(Credentials.token());

    BuyerAccounts(
        MarketRepository db,
        Orders orders,
        BuyerSessions sessions,
        RequestLimiter limiter,
        CommerceEvents notices
    ) {
        this.notices = notices;
        this.db = db;
        this.orders = orders;
        this.sessions = sessions;
        this.limiter = limiter;
    }

    @Transactional
    public Map<String, Object> register(Map<String, Object> b, String address) {
        limiter.limit(address, "buyer-signup", 8);
        var password = Credentials.password(b, "password");
        require(password.length() >= 12 && !password.isBlank(), "Choose a 12–180 character password.");
        String id = UUID.randomUUID().toString();
        db.write(
            "INSERT INTO buyer_accounts(id,email,display_name,password_hash) VALUES(?,?,?,?)",
            id,
            email(b),
            field(b, "name", 2, 90),
            Credentials.hash(password)
        );
        notices.business("customer.registered", id, id);
        return profile(id);
    }

    Map<String, Object> login(Map<String, Object> b, String address) {
        limiter.limit(address, "buyer-login", 20);
        var rows = db.rows("SELECT id,password_hash FROM buyer_accounts WHERE email=?", email(b));
        boolean matches = Credentials.verify(
            Credentials.password(b, "password"),
            rows.isEmpty() ? dummyHash : val(rows.get(0), "passwordHash")
        );
        if (rows.isEmpty() || !matches) throw new ResponseStatusException(
            HttpStatus.UNAUTHORIZED,
            "Incorrect customer email or password."
        );
        var id = val(rows.get(0), "id");
        var out = profile(id);
        out.putAll(sessions.open(id));
        return out;
    }

    Map<String, Object> profile(String id) {
        return db.one("SELECT id,email,display_name AS name FROM buyer_accounts WHERE id=?", id);
    }

    PageResult<Map<String, Object>> history(String id, Map<String, String> q) {
        String join = " FROM buyer_orders b JOIN market_orders o ON o.id=b.order_id WHERE b.buyer_id=?";
        return db.page(
            "SELECT COUNT(*)" + join,
            "SELECT o.id,o.total,o.status,o.payment_status,o.created_at" +
                join +
                " ORDER BY o.created_at DESC,o.id",
            List.of(id),
            PageQuery.from(q)
        );
    }

    @Transactional(readOnly = true)
    public Map<String, Object> receipt(String buyer, String order) {
        db.one("SELECT order_id FROM buyer_orders WHERE buyer_id=? AND order_id=?", buyer, order);
        return orders.receipt(orders.get(order), true);
    }
}
