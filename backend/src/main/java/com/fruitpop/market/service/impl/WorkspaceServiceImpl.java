package com.fruitpop.market.service.impl;

import static com.fruitpop.market.utility.Inputs.*;

import com.fruitpop.market.authentication.AccountAccessChanged;
import com.fruitpop.market.authentication.Credentials;
import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.authentication.StaffRole;
import com.fruitpop.market.repository.CatalogRepository;
import com.fruitpop.market.repository.MarketRepository;
import com.fruitpop.market.service.CollectionService;
import com.fruitpop.market.service.WorkspaceService;
import java.lang.management.ManagementFactory;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class WorkspaceServiceImpl implements WorkspaceService {

    final MarketRepository db;
    private final ApplicationEventPublisher events;
    private final boolean demo;
    final Orders orders;
    final Fulfillment delivery;
    final Connections ports;
    final Studio studio;
    final Coupons coupons;
    private final CollectionService lists;
    private final CatalogRepository catalog;

    WorkspaceServiceImpl(
        MarketRepository db,
        ApplicationEventPublisher events,
        @Value("${app.demo}") boolean demo,
        Orders orders,
        Fulfillment delivery,
        Connections ports,
        Studio studio,
        Coupons coupons,
        CollectionService lists,
        CatalogRepository catalog
    ) {
        this.db = db;
        this.events = events;
        this.demo = demo;
        this.orders = orders;
        this.delivery = delivery;
        this.ports = ports;
        this.studio = studio;
        this.coupons = coupons;
        this.lists = lists;
        this.catalog = catalog;
    }

    @Override
    public Object coupons(String mobile, StaffPrincipal actor) {
        actor.requireManager();
        return coupons.assigned(phone(Map.of("phone", mobile)));
    }

    @Override
    public Object issue(String mobile, Map<String, Object> b, StaffPrincipal actor) {
        actor.requireManager();
        return coupons.issue(phone(Map.of("phone", mobile)), b);
    }

    @Override
    public Object toggleCoupon(String id, Map<String, Object> b, StaffPrincipal actor) {
        actor.requireManager();
        coupons.setEnabled(id, b);
        return Map.of("ok", true);
    }

    @Override
    public Map<String, Object> workspace(StaffPrincipal actor, Map<String, String> params) {
        String view = val(params, "view");
        var s = actor.workspace();
        boolean admin = s.admin();
        String vendor = s.vendor();
        var out = new LinkedHashMap<String, Object>();
        out.put("demo", demo);
        out.put("role", admin ? "Manager" : "Vendor");
        out.put("vendorId", vendor);
        out.put("products", catalog.inventory(admin ? null : vendor));
        out.put("vendors", catalog.shops(admin ? null : vendor));
        out.put(
            "stats",
            admin
                ? db.one(
                      "SELECT COUNT(*) AS orders,COALESCE(SUM(CASE WHEN status NOT IN ('Cancelled','Awaiting payment') THEN total ELSE 0 END),0) AS order_value FROM market_orders"
                  )
                : db.one(
                      "SELECT COUNT(DISTINCT o.id) AS orders,COALESCE(SUM(CASE WHEN o.status NOT IN ('Cancelled','Awaiting payment') THEN l.price*l.quantity ELSE 0 END),0) AS order_value FROM market_orders o JOIN order_lines l ON o.id=l.order_id WHERE l.vendor_id=?",
                      vendor
                  )
        );
        var orderPage = lists.orders(actor, view.equals("orders") ? params : Map.of());
        out.put("orders", orderPage.content());
        out.put("ordersTotal", orderPage.totalElements());
        var cfg = studio.publicSettings();
        if (admin) cfg.putAll(studio.policy());
        out.put("settings", cfg);
        if (admin) {
            var templates = db.rows("SELECT * FROM stationery_templates ORDER BY title");
            out.put("templates", templates);
            cfg.put(
                "defaultTemplateId",
                templates
                    .stream()
                    .filter(t -> yes(t, "isDefault"))
                    .map(t -> val(t, "id"))
                    .findFirst()
                    .orElse("")
            );
            var customerPage = lists.customers(actor, view.equals("customers") ? params : Map.of());
            out.put("customers", customerPage.content());
            out.put("customersTotal", customerPage.totalElements());
            var connections = db.rows("SELECT * FROM integrations ORDER BY kind, name");
            for (var c : connections) {
                String code = val(c, "code");
                c.put("configured", ports.configured(code));
                c.put("target", ports.routes.target(code));
                c.put("requiredKeys", Connections.KEYS.get(code));
            }
            out.put("integrations", connections);
            out.put("events", db.rows("SELECT * FROM integration_events ORDER BY created_at DESC LIMIT 30"));
            long start = System.nanoTime();
            db.count("SELECT 1");
            out.put(
                "health",
                Map.of(
                    "databaseMs",
                    Math.max(1, (System.nanoTime() - start) / 1000000),
                    "uptimeSeconds",
                    ManagementFactory.getRuntimeMXBean().getUptime() / 1000,
                    "todayViews",
                    db.count("SELECT COALESCE(SUM(views),0) FROM market_visits WHERE visit_day=CURRENT_DATE"),
                    "database",
                    db.engine(),
                    "checkedAt",
                    java.time.Instant.now().toString()
                )
            );
        }
        return out;
    }

    @Override
    @Transactional
    public Map<String, String> saveVendor(Map<String, Object> b, StaffPrincipal actor) {
        var user = actor.workspace();
        var locked = studio.lockPolicy();
        String id = val(b, "id");
        user.requireShop(id);
        String name = field(b, "name", 2, 90),
            location = field(b, "location", 2, 100),
            bio = field(b, "bio", 8, 600),
            pw = Credentials.password(b, "password");
        if (!pw.isEmpty()) require(
            !pw.isBlank() && pw.length() >= 10,
            "Use a vendor password of 10–180 characters."
        );
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
            db.write(
                "INSERT INTO shops(id,name,location,bio,color,active) VALUES(?,?,?,?,?,?)",
                id,
                name,
                location,
                bio,
                "#e7ebd5",
                yes(b, "active")
            );
        } else {
            db.one("SELECT id FROM shops WHERE id=?", id);
            db.write("UPDATE shops SET name=?,location=?,bio=? WHERE id=?", name, location, bio, id);
            if (user.admin()) {
                var policy = locked;
                require(
                    yes(b, "active") ||
                        !"Single".equals(policy.get("vendorMode")) ||
                        !id.equals(policy.get("singleShop")),
                    "Select a different single shop before pausing this one."
                );
                db.write("UPDATE shops SET active=? WHERE id=?", yes(b, "active"), id);
            }
        }
        if (!pw.isBlank()) {
            db.write("UPDATE shops SET password_hash=? WHERE id=?", Credentials.hash(pw), id);
        }
        if (!pw.isBlank() || (user.admin() && !yes(b, "active"))) {
            events.publishEvent(new AccountAccessChanged(StaffRole.VENDOR, id));
        }
        return Map.of("id", id);
    }

    @Override
    public Map<String, Boolean> customer(Map<String, Object> b, StaffPrincipal actor) {
        actor.requireManager();
        String phone = phone(b),
            name = field(b, "name", 2, 90),
            address = field(b, "address", 8, 400),
            area = val(b, "area");
        require(AREAS.contains(area), "Choose a delivery area.");
        db.one("SELECT phone FROM customers WHERE phone=?", phone);
        db.write("UPDATE customers SET name=?,address=?,area=? WHERE phone=?", name, address, area, phone);
        return Map.of("ok", true);
    }

    @Override
    public Map<String, Boolean> change(String id, Map<String, Object> b, StaffPrincipal actor) {
        actor.requireManager();
        orders.change(id, val(b, "status"));
        return Map.of("ok", true);
    }

    @Override
    @Transactional
    public Map<String, Boolean> pack(String id, StaffPrincipal actor) {
        var s = actor.workspace();
        require(!s.admin(), "Use the order status menu instead.");
        // Check ownership in the locking query, before reading state or returning any order-specific message.
        var order = db.one("""
            SELECT o.status FROM market_orders o WHERE o.id=? AND EXISTS
            (SELECT 1 FROM order_lines l WHERE l.order_id=o.id AND l.vendor_id=?) FOR UPDATE
            """, id, s.vendor());
        require(List.of("Placed", "Confirmed", "Packed").contains(val(order, "status")), "This order is not ready to pack.");
        db.write("UPDATE order_lines SET packed=true WHERE vendor_id=? AND order_id=?", s.vendor(), id);
        return Map.of("ok", true);
    }

    @Override
    public Map<String, Object> dispatch(String id, Map<String, Object> b, StaffPrincipal actor) {
        actor.requireManager();
        return delivery.dispatch(id, val(b, "provider"));
    }

    @Override
    @Transactional
    public Map<String, Boolean> reconcile(String id, Map<String, Object> b, StaffPrincipal actor) {
        actor.requireManager();
        var shipment = db.one("SELECT * FROM shipments WHERE order_id=? FOR UPDATE", id);
        require("Needs review".equals(shipment.get("status")), "No uncertain booking to reconcile.");
        if (yes(b, "notBooked")) db.write("DELETE FROM shipments WHERE order_id=?", id);
        else delivery.complete(id, field(b, "reference", 2, 90), "Linked by manager after reconciliation");
        return Map.of("ok", true);
    }

    @Override
    @Transactional
    public Map<String, Boolean> settings(Map<String, Object> b, StaffPrincipal actor) {
        actor.requireManager();
        if (b.containsKey("vendorMode")) studio.savePolicy(b);
        String name = field(b, "name", 2, 40),
            email = field(b, "supportEmail", 4, 120),
            courier = val(b, "preferredCourier");
        require(
            email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") && COURIERS.contains(courier),
            "Check your support email and preferred courier."
        );
        if (yes(b, "autoDispatch")) require(
            db.count("SELECT COUNT(*) FROM integrations WHERE code=? AND enabled=true", courier) > 0,
            "Enable your preferred courier before turning on automatic dispatch."
        );
        db.write(
            "UPDATE site_settings SET name=?,support_email=?,delivery_fee=?,free_shipping=?,maintenance=?,auto_dispatch=?,preferred_courier=? WHERE id=1",
            name,
            email,
            num(b, "deliveryFee", 0, 10000),
            num(b, "freeShipping", 0, 100000),
            yes(b, "maintenance"),
            yes(b, "autoDispatch"),
            courier
        );
        return Map.of("ok", true);
    }

    @Override
    public Map<String, Boolean> connection(String code, Map<String, Object> b, StaffPrincipal actor) {
        actor.requireManager();
        db.one("SELECT code FROM integrations WHERE code=?", code);
        boolean live = yes(b, "liveMode");
        if (live) ports.ready(code);
        db.write(
            "UPDATE integrations SET enabled=?,live_mode=?,last_result='' WHERE code=?",
            yes(b, "enabled"),
            live,
            code
        );
        return Map.of("ok", true);
    }

    @Override
    public Map<String, String> check(String code, StaffPrincipal actor) {
        actor.requireManager();
        var c = db.one("SELECT * FROM integrations WHERE code=?", code);
        String message = !yes(c, "enabled")
            ? "Disabled — enable this connection to use it."
            : !yes(c, "liveMode")
              ? "Demo configuration ready. No external request was sent."
              : ports.configured(code)
                ? "Required server credentials are present. Provider acceptance is checked on use."
                : "Server credentials are incomplete.";
        db.write("UPDATE integrations SET last_result=? WHERE code=?", message, code);
        return Map.of("message", message);
    }

    @Override
    public Map<String, Boolean> retry(String id, StaffPrincipal actor) {
        actor.requireManager();
        require(
            db.write(
                "UPDATE integration_events SET status='Pending',message='' WHERE id=? AND status='Failed'",
                id
            ) == 1,
            "Only failed events can be retried."
        );
        return Map.of("ok", true);
    }
}
