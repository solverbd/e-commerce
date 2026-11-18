package com.fruitpop.market;

import static com.fruitpop.market.Data.*;

import jakarta.servlet.http.HttpServletRequest;
import java.lang.management.ManagementFactory;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staff")
class WorkspaceController {

    final Data db;
    final StaffAccess access;
    final Orders orders;
    final Fulfillment delivery;
    final Connections ports;
    final Studio studio;
    final Coupons coupons;

    WorkspaceController(
        Data db,
        StaffAccess access,
        Orders orders,
        Fulfillment delivery,
        Connections ports,
        Studio studio,
        Coupons coupons
    ) {
        this.db = db;
        this.access = access;
        this.orders = orders;
        this.delivery = delivery;
        this.ports = ports;
        this.studio = studio;
        this.coupons = coupons;
    }

    @GetMapping("/customers/{mobile}/coupons")
    Object coupons(@PathVariable String mobile, HttpServletRequest r) {
        access.owner(r);
        return coupons.assigned(phone(Map.of("phone", mobile)));
    }

    @PostMapping("/customers/{mobile}/coupons")
    Object issue(@PathVariable String mobile, @RequestBody Map<String, Object> b, HttpServletRequest r) {
        access.owner(r);
        return coupons.issue(phone(Map.of("phone", mobile)), b);
    }

    @PostMapping("/coupons/{id}/state")
    Object toggleCoupon(@PathVariable String id, @RequestBody Map<String, Object> b, HttpServletRequest r) {
        access.owner(r);
        coupons.setEnabled(id, b);
        return Map.of("ok", true);
    }

    @GetMapping("/workspace")
    Map<String, Object> workspace(HttpServletRequest r, @RequestParam Map<String, String> params) {
        int pagesize = 25,
            page = params.containsKey("page") ? num(params, "page", 0, 100000) : 0;
        String view = val(params, "view"),
            query = field(params, "q", 0, 120),
            status = field(params, "status", 0, 24);
        var s = access.get(r);
        boolean admin = s.admin();
        String vendor = s.vendor();
        Object[] args = admin ? new Object[] {} : new Object[] { vendor };
        var out = new LinkedHashMap<String, Object>();
        out.put("demo", access.demo);
        out.put("role", admin ? "Manager" : "Vendor");
        out.put("vendorId", vendor);
        out.put(
            "products",
            db.rows(
                "SELECT f.*,s.name AS vendor_name,COALESCE(fr.featured,false) AS featured,COALESCE(fr.warn_at,20) AS warn_at,COALESCE(fr.unit_cost,0) AS unit_cost FROM fruits f JOIN shops s ON s.id=f.vendor_id LEFT JOIN fruit_rules fr ON fr.product_id=f.id " +
                    (admin ? "" : "WHERE f.vendor_id=? ") +
                    "ORDER BY position_no",
                args
            )
        );
        out.put(
            "vendors",
            db.rows(
                "SELECT id,name,location,bio,color,active FROM shops " +
                    (admin ? "" : "WHERE id=? ") +
                    "ORDER BY name",
                args
            )
        );
        String scope = admin
            ? "WHERE 1=1 "
            : "WHERE EXISTS (SELECT 1 FROM order_lines l WHERE l.order_id=o.id AND l.vendor_id=?) ";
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
        var orderArgs = new ArrayList<Object>(Arrays.asList(args));
        String filter = scope;
        if (view.equals("orders") && !query.isEmpty()) {
            filter += "AND LOWER(CONCAT(o.id,' ',o.customer_name,' ',o.phone)) LIKE ? ";
            orderArgs.add("%" + query.toLowerCase(Locale.ROOT) + "%");
        }
        if (view.equals("orders") && !status.isEmpty() && !status.equals("All")) {
            filter += "AND o.status=? ";
            orderArgs.add(status);
        }
        out.put(
            "ordersTotal",
            db.count("SELECT COUNT(*) FROM market_orders o " + filter, orderArgs.toArray())
        );
        orderArgs.add(pagesize);
        orderArgs.add(view.equals("orders") ? page * pagesize : 0);
        var sales = db.rows(
            "SELECT o.id,o.customer_name,o.phone,o.address,o.area,o.note,o.status,o.payment_method,o.payment_status,o.payment_mode,o.subtotal,o.delivery,o.subtotal+o.delivery-o.total AS discount,o.total,o.created_at FROM market_orders o " +
                filter +
                "ORDER BY o.created_at DESC,o.id DESC LIMIT ? OFFSET ?",
            orderArgs.toArray()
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
        out.put("orders", sales);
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
            String customerFilter = "";
            var ca = new ArrayList<Object>();
            if (view.equals("customers") && !query.isEmpty()) {
                customerFilter = "WHERE LOWER(CONCAT(c.name,' ',c.phone,' ',c.area)) LIKE ? ";
                ca.add("%" + query.toLowerCase(Locale.ROOT) + "%");
            }
            out.put(
                "customersTotal",
                db.count("SELECT COUNT(*) FROM customers c " + customerFilter, ca.toArray())
            );
            ca.add(pagesize);
            ca.add(view.equals("customers") ? page * pagesize : 0);
            out.put(
                "customers",
                db.rows(
                    "SELECT c.*,COUNT(o.id) AS order_count,COALESCE(SUM(CASE WHEN o.status NOT IN ('Cancelled','Awaiting payment') THEN o.total ELSE 0 END),0) AS spent,MAX(o.created_at) AS last_order FROM customers c LEFT JOIN market_orders o ON o.phone=c.phone " +
                        customerFilter +
                        "GROUP BY c.phone,c.name,c.address,c.area ORDER BY last_order DESC,c.phone LIMIT ? OFFSET ?",
                    ca.toArray()
                )
            );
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

    @PostMapping("/products")
    @Transactional
    Map<String, String> saveProduct(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        var staff = access.get(r);
        String id = val(b, "id"),
            vendor = field(b, "vendorId", 1, 42);
        access.scope(staff, vendor);
        db.one("SELECT id FROM shops WHERE id=?", vendor);
        String name = field(b, "name", 2, 90),
            category = val(b, "category"),
            unit = field(b, "unit", 1, 24),
            photo = val(b, "photo"),
            badge = field(b, "badge", 0, 24),
            description = field(b, "description", 5, 700);
        int price = num(b, "price", 1, 100000),
            stock = num(b, "stock", 0, 1000000);
        require(
            CATEGORIES.contains(category) && PHOTOS.containsKey(photo),
            "Select a valid category and product photo."
        );
        if (id.isBlank()) {
            id = UUID.randomUUID().toString();
            db.write(
                "INSERT INTO fruits(id,vendor_id,name,category,price,unit,stock,badge,photo,color,description,listed,position_no) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",
                id,
                vendor,
                name,
                category,
                price,
                unit,
                stock,
                badge,
                photo,
                PHOTOS.get(photo),
                description,
                yes(b, "listed"),
                db.count("SELECT COALESCE(MAX(position_no),0)+1 FROM fruits")
            );
        } else {
            var old = db.one("SELECT * FROM fruits WHERE id=? FOR UPDATE", id);
            access.scope(staff, val(old, "vendorId"));
            if (b.containsKey("previousStock")) require(
                num(b, "previousStock", 0, 1000000) == (int) old.get("stock"),
                "Stock has changed. Refresh and review the current quantity."
            );
            db.write(
                "UPDATE fruits SET vendor_id=?,name=?,category=?,price=?,unit=?,stock=?,badge=?,photo=?,color=?,description=?,listed=? WHERE id=?",
                vendor,
                name,
                category,
                price,
                unit,
                stock,
                badge,
                photo,
                PHOTOS.get(photo),
                description,
                yes(b, "listed"),
                id
            );
        }
        db.write(
            "UPDATE fruits SET weight_grams=? WHERE id=?",
            Studio.grams(unit, num(b, "weightGrams", 1, 100000)),
            id
        );
        var oldRule = db.rows("SELECT * FROM fruit_rules WHERE product_id=?", id);
        var previous = oldRule.isEmpty() ? Map.<String, Object>of() : oldRule.get(0);
        int warn = b.containsKey("warnAt")
            ? num(b, "warnAt", 0, 1000000)
            : ((Number) previous.getOrDefault("warnAt", 20)).intValue();
        var cost = Studio.amount(b.getOrDefault("unitCost", previous.getOrDefault("unitCost", 0)));
        require(cost.compareTo(new java.math.BigDecimal("9999999999.99")) <= 0, "Unit cost exceeds limit.");
        boolean featured =
            staff.admin() && b.containsKey("featured") ? yes(b, "featured") : yes(previous, "featured");
        db.write(
            "INSERT INTO fruit_rules VALUES(?,?,?,?) ON DUPLICATE KEY UPDATE featured=?,warn_at=?,unit_cost=?",
            id,
            featured,
            warn,
            cost,
            featured,
            warn,
            cost
        );
        return Map.of("id", id);
    }

    @PostMapping("/vendors")
    @Transactional
    Map<String, String> saveVendor(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        var user = access.get(r);
        var locked = studio.lockPolicy();
        String id = val(b, "id");
        access.scope(user, id);
        String name = field(b, "name", 2, 90),
            location = field(b, "location", 2, 100),
            bio = field(b, "bio", 8, 600),
            pw = val(b, "password");
        if (!pw.isEmpty()) require(
            pw.length() >= 10 && pw.length() <= 180,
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
            db.write("UPDATE shops SET password_hash=? WHERE id=?", StaffAccess.hash(pw), id);
            access.revoke(id);
        }
        return Map.of("id", id);
    }

    @PostMapping("/customers")
    Map<String, Boolean> customer(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        access.owner(r);
        String phone = phone(b),
            name = field(b, "name", 2, 90),
            address = field(b, "address", 8, 400),
            area = val(b, "area");
        require(AREAS.contains(area), "Choose a delivery area.");
        db.one("SELECT phone FROM customers WHERE phone=?", phone);
        db.write("UPDATE customers SET name=?,address=?,area=? WHERE phone=?", name, address, area, phone);
        return Map.of("ok", true);
    }

    @PostMapping("/orders/{id}/status")
    Map<String, Boolean> change(
        @PathVariable("id") String id,
        @RequestBody Map<String, Object> b,
        HttpServletRequest r
    ) {
        access.owner(r);
        orders.change(id, val(b, "status"));
        return Map.of("ok", true);
    }

    @PostMapping("/orders/{id}/pack")
    Map<String, Boolean> pack(@PathVariable("id") String id, HttpServletRequest r) {
        var s = access.get(r);
        require(!s.admin(), "Use the order status menu instead.");
        require(
            List.of("Placed", "Confirmed", "Packed").contains(val(orders.get(id), "status")),
            "This order is not ready to pack."
        );
        require(
            db.write("UPDATE order_lines SET packed=true WHERE vendor_id=? AND order_id=?", s.vendor(), id) >
                0,
            "No items from your shop in this order."
        );
        return Map.of("ok", true);
    }

    @PostMapping("/orders/{id}/dispatch")
    Map<String, Object> dispatch(
        @PathVariable("id") String id,
        @RequestBody Map<String, Object> b,
        HttpServletRequest r
    ) {
        access.owner(r);
        return delivery.dispatch(id, val(b, "provider"));
    }

    @PostMapping("/orders/{id}/reconcile")
    @Transactional
    Map<String, Boolean> reconcile(
        @PathVariable("id") String id,
        @RequestBody Map<String, Object> b,
        HttpServletRequest r
    ) {
        access.owner(r);
        var shipment = db.one("SELECT * FROM shipments WHERE order_id=? FOR UPDATE", id);
        require("Needs review".equals(shipment.get("status")), "No uncertain booking to reconcile.");
        if (yes(b, "notBooked")) db.write("DELETE FROM shipments WHERE order_id=?", id);
        else delivery.complete(id, field(b, "reference", 2, 90), "Linked by manager after reconciliation");
        return Map.of("ok", true);
    }

    @PostMapping("/settings")
    @Transactional
    Map<String, Boolean> settings(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        access.owner(r);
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

    @PostMapping("/integrations/{code}")
    Map<String, Boolean> connection(
        @PathVariable("code") String code,
        @RequestBody Map<String, Object> b,
        HttpServletRequest r
    ) {
        access.owner(r);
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

    @PostMapping("/integrations/{code}/check")
    Map<String, String> check(@PathVariable("code") String code, HttpServletRequest r) {
        access.owner(r);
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

    @PostMapping("/events/{id}/retry")
    Map<String, Boolean> retry(@PathVariable("id") String id, HttpServletRequest r) {
        access.owner(r);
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
