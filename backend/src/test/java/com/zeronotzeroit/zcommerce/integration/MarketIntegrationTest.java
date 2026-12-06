package com.zeronotzeroit.zcommerce.integration;

import static org.junit.jupiter.api.Assertions.*;

import com.auth0.jwt.JWT;
import com.fasterxml.jackson.databind.*;
import com.zeronotzeroit.zcommerce.access.repository.StaffAccountRepository;
import com.zeronotzeroit.zcommerce.access.service.impl.AuthenticationServiceImpl;
import com.zeronotzeroit.zcommerce.authentication.StaffRole;
import com.zeronotzeroit.zcommerce.authentication.StaffSessions;
import com.zeronotzeroit.zcommerce.backup.service.impl.BackupServiceImpl;
import com.zeronotzeroit.zcommerce.backup.service.impl.SnapshotWriter;
import com.zeronotzeroit.zcommerce.bootstrap.MarketSeed;
import com.zeronotzeroit.zcommerce.config.ProviderRoutes;
import com.zeronotzeroit.zcommerce.integrations.Connections;
import com.zeronotzeroit.zcommerce.newsletter.service.impl.NewsletterServiceImpl;
import com.zeronotzeroit.zcommerce.studio.service.impl.Studio;
import com.zeronotzeroit.zcommerce.testing.FixtureTime;
import com.zeronotzeroit.zcommerce.utility.Inputs;
import com.zeronotzeroit.zcommerce.utility.MarketRules;
import com.zeronotzeroit.zcommerce.utility.RequestLimiter;
import com.zeronotzeroit.zcommerce.workspace.service.impl.Fulfillment;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;

/** Real HTTP tests; use only the runner-owned, verified MySQL fixture. */
class MarketIntegrationTest extends MarketHttpFixture {

    Map<String, Object> basket(String method, List<Map<String, Object>> items) {
        var b = new LinkedHashMap<String, Object>();
        b.put("requestKey", UUID.randomUUID().toString());
        b.put("name", "Sample Buyer");
        b.put("phone", "01700000000");
        b.put("address", "House 12, Test Road");
        b.put("area", "Dhanmondi");
        b.put("paymentMethod", method);
        b.put("items", items);
        return b;
    }

    Map<String, Object> item(String id, int quantity) {
        return Map.of("productId", id, "quantity", quantity);
    }

    int stock(String id) {
        return db.count("SELECT stock FROM fruits WHERE id=?", id);
    }

    JsonNode order(String method) throws Exception {
        return ok("/orders", basket(method, List.of(item("mango", 2), item("strawberry", 1))), null);
    }

    @Test
    void catalogAndPrivateWorkspace() throws Exception {
        var store = ok("/store", null, null);
        assertEquals("Z Commerce", store.at("/settings/name").asText());
        assertEquals(10, store.path("products").size());
        assertEquals(4, store.path("vendors").size());
        assertEquals(401, call("/staff/workspace", null, null).statusCode());
        assertFalse(store.toString().contains("passwordHash"));
        assertEquals(6, ok("/staff/workspace", null, admin).path("integrations").size());
    }

    @Test
    void checkoutUsesServerPricesAndIsReplaySafe() throws Exception {
        var b = basket("COD", List.of(item("mango", 2), item("strawberry", 1)));
        b.put("total", 1);
        var o = ok("/orders", b, null);
        assertTrue(o.path("id").asText().matches("ZC-[0-9A-F]{12}"));
        assertEquals(680, o.path("subtotal").asInt());
        assertEquals(740, o.path("total").asInt());
        assertEquals(83, stock("mango"));
        assertEquals(o.path("id"), ok("/orders", b, null).path("id"));
        assertEquals(83, stock("mango"));
        assertEquals(1, db.count("SELECT COUNT(*) FROM customers"));
        var t = ok("/orders/track", Map.of("id", o.path("id").asText(), "phone", "01700000000"), null);
        assertFalse(t.has("receiptToken"));
        assertEquals(
            404,
            call(
                "/orders/track",
                Map.of("id", o.path("id").asText(), "phone", "01711111111"),
                null
            ).statusCode()
        );
    }

    @Test
    void failureRollsBackTheEntireBasket() throws Exception {
        assertEquals(
            409,
            call(
                "/orders",
                basket("COD", List.of(item("mango", 3), item("strawberry", 99))),
                null
            ).statusCode()
        );
        assertEquals(85, stock("mango"));
        assertEquals(0, db.count("SELECT COUNT(*) FROM market_orders"));
        assertEquals(400, call("/orders", basket("COD", List.of(item("mango", 0))), null).statusCode());
    }

    @Test
    void onlyOneCheckoutCanClaimTheLastUnit() throws Exception {
        db.write("UPDATE fruits SET stock=1 WHERE id='mango'");
        var pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> buy = () ->
                call("/orders", basket("COD", List.of(item("mango", 1))), null).statusCode();
            var fs = pool.invokeAll(List.of(buy, buy));
            var statuses = new ArrayList<>(List.of(fs.get(0).get(), fs.get(1).get()));
            Collections.sort(statuses);
            assertEquals(List.of(201, 409), statuses);
            assertEquals(0, stock("mango"));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void cancellationRestoresExactlyOnceAndKeepsHistory() throws Exception {
        var o = order("COD");
        String id = o.path("id").asText();
        String path = "/staff/orders/" + id + "/status";
        assertEquals(400, call(path, Map.of("status", "Delivered"), admin).statusCode());
        ok(path, Map.of("status", "Cancelled"), admin);
        ok(path, Map.of("status", "Cancelled"), admin);
        assertEquals(85, stock("mango"));
        assertEquals(48, stock("strawberry"));
        assertEquals(2, db.count("SELECT COUNT(*) FROM order_lines WHERE order_id=?", id));
    }

    @Test
    void vendorSeesOnlyTheirOwnItems() throws Exception {
        order("COD");
        String token = ok("/staff/login", Map.of("vendorId", "padma", "password", shopPassword), null).path("token").asText();
        var ws = ok("/staff/workspace", null, token);
        assertEquals(1, ws.path("vendors").size());
        assertFalse(ws.has("customers"));
        assertFalse(ws.has("integrations"));
        assertEquals(1, ws.at("/orders/0/items").size());
        assertEquals(360, ws.at("/orders/0/total").asInt());
        var p = db.one("SELECT * FROM fruits WHERE id='strawberry'");
        assertEquals(403, call("/staff/products", p, token).statusCode());
        assertEquals(403, call("/staff/settings", db.settings(), token).statusCode());
    }

    @Test
    void demoPaymentRequiresReceiptAndCannotGoLive() throws Exception {
        var o = order("Online");
        String id = o.path("id").asText(),
            token = o.path("receiptToken").asText();
        assertEquals("Awaiting payment", o.path("status").asText());
        assertEquals(
            404,
            call("/payments/" + id + "/demo-confirm", Map.of("token", "invalid"), null).statusCode()
        );
        var paid = ok("/payments/" + id + "/demo-confirm", Map.of("token", token), null);
        assertEquals("Paid", paid.path("paymentStatus").asText());
        assertEquals("Placed", paid.path("status").asText());
        assertEquals(
            400,
            call(
                "/staff/integrations/sslcommerz",
                Map.of("enabled", true, "liveMode", true),
                admin
            ).statusCode()
        );
    }

    @Test
    void automatedDeliveryIsIdempotentForEveryCourier() throws Exception {
        for (String courier : Inputs.COURIERS) {
            var o = order("COD");
            String id = o.path("id").asText();
            var cfg = db.settings();
            cfg.put("autoDispatch", true);
            cfg.put("preferredCourier", courier);
            ok("/staff/settings", cfg, admin);
            ok("/staff/orders/" + id + "/status", Map.of("status", "Confirmed"), admin);
            var worker = context.getBean(Fulfillment.class);
            worker.jobs();
            worker.jobs();
            var shipment = db.one("SELECT * FROM shipments WHERE order_id=?", id);
            assertEquals(courier, shipment.get("provider"));
            assertTrue(shipment.get("referenceNo").toString().startsWith("DEMO-"));
            assertEquals(1, db.count("SELECT COUNT(*) FROM shipments WHERE order_id=?", id));
            assertEquals(
                "Dispatched",
                db.one("SELECT status FROM market_orders WHERE id=?", id).get("status")
            );
            ok("/staff/orders/" + id + "/status", Map.of("status", "Delivered"), admin);
        }
        assertTrue(db.count("SELECT COUNT(*) FROM integration_events WHERE status='Simulated'") > 0);
    }

    @Test
    void maintenanceAndDisabledGatewaysAreEnforced() throws Exception {
        var cfg = db.settings();
        cfg.put("maintenance", true);
        ok("/staff/settings", cfg, admin);
        assertEquals(503, call("/orders", basket("COD", List.of(item("mango", 1))), null).statusCode());
        cfg.put("maintenance", false);
        ok("/staff/settings", cfg, admin);
        ok("/staff/integrations/sslcommerz", Map.of("enabled", false, "liveMode", false), admin);
        assertEquals(400, call("/orders", basket("Online", List.of(item("mango", 1))), null).statusCode());
        assertFalse(ok("/store", null, null).path("onlinePayment").asBoolean());
    }

    @Test
    void productAndShopChangesReachTheCatalog() throws Exception {
        var p = db.one("SELECT * FROM fruits WHERE id='mango'");
        p.put("price", 210);
        p.put("stock", 9);
        ok("/staff/products", p, admin);
        assertEquals(210, ok("/store", null, null).at("/products/0/price").asInt());
        var shop = db.one("SELECT * FROM shops WHERE id='padma'");
        shop.put("active", false);
        ok("/staff/vendors", shop, admin);
        var store = ok("/store", null, null);
        assertEquals(3, store.path("vendors").size());
        assertEquals(8, store.path("products").size());
        assertEquals(409, call("/orders", basket("COD", List.of(item("mango", 1))), null).statusCode());
    }

    @Test
    void freeDeliveryAndCustomerAddressSnapshots() throws Exception {
        var o = ok("/orders", basket("COD", List.of(item("mango", 9))), null);
        assertEquals(0, o.path("delivery").asInt());
        ok(
            "/staff/customers",
            Map.of(
                "phone",
                "01700000000",
                "name",
                "Sample Buyer",
                "address",
                "Updated Test Address",
                "area",
                "Gulshan"
            ),
            admin
        );
        assertEquals(
            "House 12, Test Road",
            db.one("SELECT address FROM market_orders WHERE id=?", o.path("id").asText()).get("address")
        );
        assertEquals(
            "Updated Test Address",
            db.one("SELECT address FROM customers WHERE phone='01700000000'").get("address")
        );
    }

    @Test
    void searchesAndMetricsUseTheWholeOrderBook() throws Exception {
        order("COD");
        var b = basket("COD", List.of(item("kiwi", 1)));
        b.put("name", "Second Buyer");
        b.put("phone", "01800000000");
        ok("/orders", b, null);
        var byName = ok("/staff/workspace?view=orders&q=Second&page=0", null, admin);
        assertEquals(1, byName.path("ordersTotal").asInt());
        assertEquals(1, byName.path("orders").size());
        assertEquals(2, byName.at("/stats/orders").asInt());
        var byPhone = ok("/staff/workspace?view=customers&q=01800000000", null, admin);
        assertEquals(1, byPhone.path("customersTotal").asInt());
        assertEquals("Second Buyer", byPhone.at("/customers/0/name").asText());
        assertEquals(0, ok("/staff/workspace?view=orders&page=1", null, admin).path("orders").size());
    }

    static final String ST = "/staff/studio/";

    Map<String, Object> config() {
        var c = db.settings();
        c.putAll(context.getBean(Studio.class).policy());
        return c;
    }

    void deliver(String id) throws Exception {
        ok("/staff/orders/" + id + "/status", Map.of("status", "Confirmed"), admin);
        ok("/staff/orders/" + id + "/dispatch", Map.of("provider", "steadfast"), admin);
        ok("/staff/orders/" + id + "/status", Map.of("status", "Delivered"), admin);
    }

    void net(String account, String expected) {
        var actual = new java.math.BigDecimal(
            db
                .one(
                    "SELECT COALESCE(SUM(debit-credit),0) AS net FROM gl_lines WHERE account_code=?",
                    account
                )
                .get("net")
                .toString()
        );
        assertEquals(
            0,
            actual.compareTo(new java.math.BigDecimal(expected)),
            account + " balance was " + actual
        );
    }

    @Test
    void modeRoundtripPreservesPastOrdersAndSettlementTerms() throws Exception {
        var old = order("COD");
        var c = config();
        c.put("vendorMode", "Single");
        c.put("singleShop", "absent");
        assertEquals(400, call("/staff/settings", c, admin).statusCode());
        c.put("singleShop", "padma");
        c.put("commissionPct", 30);
        c.put("theme", "Citrus");
        c.put("accent", "#955810");
        ok("/staff/settings", c, admin);
        var shop = ok("/store", null, null);
        assertEquals(1, shop.get("vendors").size());
        assertEquals(2, shop.get("products").size());
        assertEquals("Citrus", shop.at("/settings/theme").asText());
        assertEquals(409, call("/orders", basket("COD", List.of(item("strawberry", 1))), null).statusCode());
        var paused = db.one("SELECT * FROM shops WHERE id='padma'");
        paused.put("active", false);
        assertEquals(400, call("/staff/vendors", paused, admin).statusCode());
        String oid = old.get("id").asText();
        deliver(oid);
        net("4100", "-68");
        net("2000", "-612");
        net("4200", "-60");
        net("1000", "740");
        assertEquals(
            2,
            ok("/orders/track", Map.of("id", oid, "token", old.get("receiptToken").asText()), null)
                .at("/invoice/lines")
                .size()
        );
        var p = db.one("SELECT * FROM fruits WHERE id='mango'");
        p.put("unitCost", "80.50");
        ok("/staff/products", p, admin);
        var sale = ok("/orders", basket("COD", List.of(item("mango", 2))), null);
        c.put("vendorMode", "Multi");
        ok("/staff/settings", c, admin);
        deliver(sale.get("id").asText());
        net("5000", "161");
        net("4000", "-360");
        net("1200", "-161");
        assertEquals(4, ok("/store", null, null).get("vendors").size());
        assertEquals(2, db.count("SELECT COUNT(*) FROM market_orders"));
    }

    @Test
    void vendorSettlementCannotOverpayAndRetryIsSafe() throws Exception {
        var o = order("COD");
        deliver(o.get("id").asText());
        var b = new HashMap<String, Object>();
        b.put("vendorId", "padma");
        b.put("amount", 325);
        b.put("requestKey", UUID.randomUUID().toString());
        assertEquals(400, call(ST + "settle", b, admin).statusCode());
        b.put("amount", 324);
        var entry = ok(ST + "settle", b, admin);
        assertEquals(entry, ok(ST + "settle", b, admin));
        net("2000", "-288");
        net("1010", "-324");
    }

    @Test
    void aNonFruitProductCanBePurchasedInBothModesWithoutChangingOldReceipts() throws Exception {
        var listing = new HashMap<String,Object>(Map.of("vendorId", "padma", "name", "A5 notebook pack",
            "category", "অফিস সামগ্রী", "price", 140, "unit", "pack", "stock", 8,
            "weightGrams", 350, "listed", true, "description", "Three ruled notebooks"));
        String id = ok("/v1/product/create", listing, admin).at("/content/id").asText();
        var product = ok("/v1/product/details/"+id,null,admin).get("content");
        assertEquals("product",product.path("photo").asText());
        assertEquals("অফিস সামগ্রী",product.path("category").asText());
        String filter = java.net.URLEncoder.encode("অফিস সামগ্রী", java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(id,ok("/products?category="+filter+"&size=1",null,null).at("/content/0/id").asText());
        assertEquals(10, db.count("SELECT COUNT(*) FROM fruits WHERE id<>?",id));
        var basket = basket("COD",List.of(item(id,2)));
        var multi = ok("/orders",basket,null);
        assertEquals(340,multi.get("total").asInt()); assertEquals(6,stock(id));
        var cfg = config(); cfg.put("vendorMode","Single"); cfg.put("singleShop","berry");
        ok("/staff/settings",cfg,admin);
        assertEquals(0,ok("/products?q=notebook",null,null).get("totalElements").asInt());
        assertEquals(409,call("/orders",basket("COD",List.of(item(id,1))),null).statusCode());
        cfg.put("singleShop","padma"); ok("/staff/settings",cfg,admin);
        assertEquals(200,ok("/orders",basket("COD",List.of(item(id,1))),null).get("total").asInt());
        cfg.put("vendorMode","Multi"); ok("/staff/settings",cfg,admin);
        assertEquals(11,ok("/products",null,null).get("totalElements").asInt());
        var receipt = ok("/orders/track",Map.of("id",multi.get("id").asText(),"token",multi.get("receiptToken").asText()),null);
        assertEquals(multi.get("items"),receipt.get("items")); assertEquals("pack",receipt.at("/items/0/unit").asText());
        assertEquals(ok("/fruits/"+id+"/reviews",null,null),ok("/products/"+id+"/reviews",null,null));
        listing.put("photo","../invalid"); assertEquals(400,call("/v1/product/create",listing,admin).statusCode());
    }

    @Test
    void allUnitsHaveEnforcedMassAndProgressiveFees() throws Exception {
        var p = db.one("SELECT * FROM fruits WHERE id='mango'");
        p.put("weightGrams", 1234);
        for (String unit : List.of("piece", "set", "dozen", "kg", "g", "মণ")) {
            p.put("unit", unit);
            ok("/staff/products", p, admin);
            assertEquals(
                MarketRules.MASS.getOrDefault(unit, 1234).intValue(),
                db.count("SELECT weight_grams FROM fruits WHERE id='mango'")
            );
        }
        var o = ok("/orders", basket("COD", List.of(item("mango", 1))), null);
        assertEquals(800, o.get("delivery").asInt());
        assertEquals(40000, o.at("/items/0/weightGrams").asInt());
        var cfg = config();
        assertEquals(60, MarketRules.fee(cfg, MarketRules.amount(100), 3000));
        assertEquals(80, MarketRules.fee(cfg, MarketRules.amount(100), 3001));
        assertEquals(80, MarketRules.fee(cfg, MarketRules.amount(100), 4000));
        assertEquals(100, MarketRules.fee(cfg, MarketRules.amount(100), 4001));
        assertEquals(0, MarketRules.fee(cfg, MarketRules.amount(1500), 40000));
        p.put("unit", "bogus");
        assertEquals(400, call("/staff/products", p, admin).statusCode());
        p.put("unit", "set");
        p.put("warnAt", 100);
        p.put("stock", 10);
        ok("/staff/products", p, admin);
        assertTrue(
            ok("/staff/reports/alerts", null, admin).get("rows").toString().contains("Himsagar Mango")
        );
    }

    @Test
    void quoteConversionFreezesCommercialTermsAndPostsOnce() throws Exception {
        var q = new HashMap<String, Object>();
        q.put("kind", "Quotation");
        q.put("validUntil", MarketRules.today().plusDays(1).toString());
        q.put("customer", "Dhaka Kitchen");
        q.put("layout", "Classic");
        q.put("heading", "Fruit supply offer");
        q.put("accent", "#705253");
        q.put("footer", "Net seven days");
        q.put("lines", List.of(Map.of("productId", "mango", "quantity", 4, "price", 1)));
        var doc = ok(ST + "documents", q, admin);
        assertEquals(720, doc.path("subtotal").asInt());
        assertEquals(80, doc.path("delivery").asInt());
        assertEquals(0, db.count("SELECT COUNT(*) FROM gl_entries"));
        var order = ok("/orders", basket("COD", List.of(item("mango", 4))), null);
        assertEquals(order.get("total").asInt(), doc.get("total").asInt());
        db.write("UPDATE fruits SET price=500,weight_grams=2000 WHERE id='mango'");
        String endpoint = ST + "documents/" + doc.get("id").asText();
        var inv = ok(endpoint, Map.of("action", "Convert"), admin);
        assertEquals(inv.get("id"), ok(endpoint, Map.of("action", "Convert"), admin).get("id"));
        assertEquals(800, inv.get("total").asInt());
        assertEquals(1000, inv.at("/lines/0/weightGrams").asInt());
        assertEquals("Classic", inv.get("layoutName").asText());
        assertEquals("Net seven days", inv.get("footerNote").asText());
        net("1100", "800");
        net("4000", "-720");
        net("4200", "-80");
        ok(ST + "documents/" + inv.get("id").asText(), Map.of("action", "Paid"), admin);
        net("1100", "0");
        net("1000", "800");
        assertEquals(
            400,
            call(ST + "documents/" + inv.get("id").asText(), Map.of("action", "Void"), admin).statusCode()
        );
        q.put("kind", "Invoice");
        q.put(
            "lines",
            List.of(
                Map.of(
                    "description",
                    "Gift box",
                    "unit",
                    "set",
                    "weightGrams",
                    225,
                    "quantity",
                    2,
                    "price",
                    "199.95"
                )
            )
        );
        var custom = ok(ST + "documents", q, admin);
        assertEquals(459.90, custom.path("total").asDouble(), .001);
        ok(ST + "documents/" + custom.get("id").asText(), Map.of("action", "Void"), admin);
        net("1100", "0");
    }

    @Test
    void customStationerySurvivesTemplateEditsAndIsUsedForShopInvoices() throws Exception {
        var tmpl = new HashMap<String, Object>();
        tmpl.put("title", "Wholesale compact");
        tmpl.put("layoutName", "Minimal");
        tmpl.put("accent", "#123456");
        tmpl.put("heading", "Wholesale invoice");
        tmpl.put("footerNote", "Supply desk");
        tmpl.put("showAddress", false);
        tmpl.put("showWeights", false);
        tmpl.put("priceFirst", true);
        String id = ok(ST + "templates", tmpl, admin)
            .get("id")
            .asText();
        var cfg = config();
        cfg.put("defaultTemplateId", id);
        ok("/staff/settings", cfg, admin);
        var o = order("COD");
        deliver(o.get("id").asText());
        var inv = ok(
            "/orders/track",
            Map.of("id", o.get("id").asText(), "token", o.get("receiptToken").asText()),
            null
        ).get("invoice");
        assertEquals("Wholesale invoice", inv.get("heading").asText());
        assertTrue(inv.at("/appearance/priceFirst").asBoolean());
        assertFalse(inv.at("/appearance/showWeights").asBoolean());
        tmpl.put("id", id);
        tmpl.put("title", "New design");
        tmpl.put("accent", "#339933");
        ok(ST + "templates", tmpl, admin);
        var old = ok(ST + "documents/" + inv.get("id").asText(), null, admin);
        assertEquals("#123456", old.get("accent").asText());
        assertEquals("Wholesale compact", old.at("/appearance/templateLabel").asText());
        var q = ok(
            ST + "documents",
            Map.of(
                "templateId",
                id,
                "kind",
                "Quotation",
                "validUntil",
                MarketRules.today().toString(),
                "customer",
                "Wholesale Buyer",
                "lines",
                List.of(item("mango", 1))
            ),
            admin
        );
        var converted = ok(ST + "documents/" + q.get("id").asText(), Map.of("action", "Convert"), admin);
        assertEquals("New design", converted.at("/appearance/templateLabel").asText());
        assertEquals("#339933", converted.get("accent").asText());
    }

    @Test
    void rebrandChangesOnlyExactFactorySettingsAndLeavesIssuedDocumentsAlone() throws Exception {
        var seed = context.getBean(MarketSeed.class);
        db.write("UPDATE site_settings SET name='FruitPop',support_email='owner@example.test' WHERE id=1");
        var quote = ok(ST + "documents", Map.of("kind", "Quotation", "customer", "Sample Buyer", "address", "House 5",
            "validUntil", MarketRules.today().plusDays(7).toString(),
            "lines", List.of(item("mango", 1))), admin);
        seed.run(null);
        assertEquals("Z Commerce", db.settings().get("name"));
        assertEquals("owner@example.test", db.settings().get("supportEmail"));
        assertEquals("FruitPop", db.one("SELECT brand FROM trade_docs WHERE id=?", quote.get("id").asText()).get("brand"));
        db.write("UPDATE site_settings SET name='My store',support_email='hello@fruitpop.example' WHERE id=1");
        seed.run(null);
        seed.run(null);
        assertEquals("My store", db.settings().get("name"));
        assertEquals("hello@zcommerce.example", db.settings().get("supportEmail"));
        // Default MySQL collations are case insensitive; these are custom spellings, not defaults.
        db.write("UPDATE site_settings SET name='FRUITPOP',support_email='Hello@FruitPop.example' WHERE id=1");
        seed.run(null);
        assertEquals("FRUITPOP", db.settings().get("name"));
        assertEquals("Hello@FruitPop.example", db.settings().get("supportEmail"));
    }

    @Test
    void upgradeAddsRulesWithoutReseedingExistingShopData() throws Exception {
        var o = order("COD");
        String oid = o.get("id").asText();
        db.write("UPDATE fruits SET name='Orchard original' WHERE id='mango'");
        db.write("UPDATE site_settings SET name='Original store' WHERE id=1");
        var tables = new ArrayList<>(SnapshotWriter.TABLES.subList(10, SnapshotWriter.TABLES.size()));
        Collections.reverse(tables);
        for (String t : tables) db.write("DELETE FROM " + t);
        context.getBean(MarketSeed.class).run(null);
        context.getBean(MarketSeed.class).run(null);
        admin = ok("/staff/login", Map.of("password", managerPassword), null).get("token").asText();
        assertEquals(10, db.count("SELECT COUNT(*) FROM fruits"));
        assertEquals(10, db.count("SELECT COUNT(*) FROM fruit_rules"));
        assertEquals(15, db.count("SELECT COUNT(*) FROM gl_accounts"));
        assertEquals("Original store", db.settings().get("name"));
        assertEquals("Orchard original", ok("/store", null, null).at("/products/0/name").asText());
        assertEquals(
            "Himsagar Mango",
            db.one("SELECT name FROM order_lines WHERE order_id=? AND product_id='mango'", oid).get("name")
        );
        deliver(oid);
        net("2000", "-680");
        net("4100", "0");
    }

    @Test
    void manualBooksBalanceReverseAndPeriodLock() throws Exception {
        var b = new HashMap<String, Object>();
        b.put("date", MarketRules.today().toString());
        b.put("memo", "Opening cash");
        b.put("requestKey", UUID.randomUUID().toString());
        b.put(
            "lines",
            List.of(Map.of("account", "1000", "debit", 50), Map.of("account", "3000", "credit", 51))
        );
        assertEquals(400, call(ST + "journal", b, admin).statusCode());
        assertEquals(0, db.count("SELECT COUNT(*) FROM gl_entries"));
        b.put(
            "lines",
            List.of(Map.of("account", "1000", "debit", 50), Map.of("account", "3000", "credit", 50))
        );
        var e = ok(ST + "journal", b, admin);
        assertEquals(e, ok(ST + "journal", b, admin));
        net("1000", "50");
        ok(ST + "journal/" + e.get("id").asText() + "/reverse", Map.of(), admin);
        net("1000", "0");
        ok(ST + "close-period", Map.of("through", MarketRules.today().minusDays(1).toString()), admin);
        b.put("requestKey", UUID.randomUUID().toString());
        b.put("date", MarketRules.today().minusDays(1).toString());
        assertEquals(400, call(ST + "journal", b, admin).statusCode());
        assertEquals(
            15,
            ok(ST + "books", null, admin)
                .get("accounts")
                .size()
        );
        assertEquals(0, db.count("SELECT SUM(debit-credit) FROM gl_lines"));
    }

    @Test
    void prepaidAccountsForAdvancesBeforeRevenue() throws Exception {
        for (boolean cancel : List.of(true, false)) {
            var o = order("Online");
            String id = o.path("id").asText();
            ok("/payments/" + id + "/demo-confirm", Map.of("token", o.get("receiptToken").asText()), null);
            net("2100", "-740");
            net("4100", "0");
            if (cancel) {
                ok("/staff/orders/" + id + "/status", Map.of("status", "Cancelled"), admin);
                net("1010", "0");
            } else {
                deliver(id);
                net("4100", "-68");
                net("1010", "740");
            }
            net("2100", "0");
        }
    }

    Map<String, Object> employee() {
        var e = new HashMap<String, Object>();
        e.put("name", "Support Teammate");
        e.put("email", "agent@example.test");
        e.put("designation", "Representative");
        e.put("department", "Market care");
        e.put("joinedOn", MarketRules.today().minusDays(60).toString());
        e.put("salary", "20000.50");
        e.put("active", true);
        e.put("supportAgent", true);
        e.put("password", "fixture-only-private-pass");
        return e;
    }

    @Test
    void employeeAttendancePayrollAndScopedDeskHandoff() throws Exception {
        var e = employee();
        String eid = ok(ST + "team", e, admin)
            .get("id")
            .asText();
        e.put("id", eid);
        ok(
            ST + "attendance",
            Map.of("employeeId", eid, "day", MarketRules.today().toString(), "presence", "Present"),
            admin
        );
        var payroll = Map.of("employeeId", eid, "month", java.time.YearMonth.from(MarketRules.today()).toString());
        ok(ST + "payroll", payroll, admin);
        assertEquals(400, call(ST + "payroll", payroll, admin).statusCode());
        net("5100", "20000.50");
        net("1010", "-20000.50");
        assertFalse(
            ok(ST + "team", null, admin)
                .toString()
                .contains("password")
        );
        var rep = ok("/desk/login", e, null).get("token").asText();
        assertEquals(403, call("/staff/workspace", null, rep).statusCode());
        assertEquals(403, call(ST + "team", null, rep).statusCode());
        var t = ok("/support", Map.of(), null);
        String id = t.path("id").asText(),
            key = t.path("token").asText(),
            path = "/support/" + id;
        assertEquals(404, call(path, null, "wrong").statusCode());
        assertFalse(t.path("aiReady").asBoolean());
        assertTrue(
            ok(path, Map.of("text", "how much is shipping", "useAi", true), key)
                .path("messages")
                .toString()
                .contains("3000")
        );
        ok(path, Map.of("handoff", true), key);
        assertEquals(1, ok("/desk", null, rep).size());
        ok("/desk/" + id, Map.of("text", "Hello from the desk"), rep);
        assertTrue(ok(path, null, key).toString().contains("Hello from the desk"));
        assertEquals("Assigned", ok(path, Map.of("text", "Thank you"), key).get("stateName").asText());
        ok("/desk/" + id, Map.of("close", true), rep);
        assertEquals(400, call(path, Map.of("text", "closed"), key).statusCode());
        e.put("active", false);
        ok(ST + "team", e, admin);
        assertEquals(401, call("/desk", null, rep).statusCode());
    }

    @Test
    void onlyDeliveredPurchasersReviewAndModerationControlsScores() throws Exception {
        var o = order("COD");
        String id = o.path("id").asText();
        var b = new HashMap<String, Object>();
        b.put("orderId", id);
        b.put("token", o.get("receiptToken").asText());
        b.put("stars", 3);
        b.put("comment", "Good texture");
        b.put("author", "Test buyer");
        String path = "/fruits/mango/reviews";
        assertEquals(404, call(path, b, null).statusCode());
        deliver(id);
        ok(path, b, null);
        assertEquals(400, call(path, b, null).statusCode());
        assertEquals(1, ok(path, null, null).size());
        String review = Inputs.val(db.one("SELECT id FROM fruit_reviews WHERE order_id=?", id), "id");
        ok(ST + "reviews/" + review, Map.of("state", "Published"), admin);
        assertEquals(2, ok(path, null, null).size());
        assertEquals(4, ok("/store", null, null).at("/products/0/rating").asInt());
        assertEquals(2, ok("/store", null, null).at("/products/0/trending").asInt());
        ok(ST + "reviews/" + review, Map.of("state", "Hidden"), admin);
        assertEquals(1, ok(path, null, null).size());
    }

    @Test
    void consentCampaignQueueAndUnsubscribe() throws Exception {
        assertEquals(
            400,
            call("/newsletter/subscribe", Map.of("email", "reader@example.test"), null).statusCode()
        );
        var b = Map.of("email", "reader@example.test", "consent", true);
        var pending = ok("/newsletter/subscribe", b, null);
        var token = pending.get("previewConfirm").asText();
        assertEquals(token, ok("/newsletter/subscribe", b, null).get("previewConfirm").asText());
        assertEquals(1, db.count("SELECT COUNT(*) FROM mail_outbox"));
        ok("/newsletter/confirm", Map.of("token", token), null);
        var campaign = Map.of(
            "subject",
            "Grower notes",
            "body",
            "Today in the orchards",
            "state",
            "Scheduled"
        );
        String id = ok(ST + "news", campaign, admin)
            .get("id")
            .asText();
        var news = context.getBean(NewsletterServiceImpl.class);
        news.deliver();
        news.deliver();
        assertEquals(
            1,
            db.count("SELECT COUNT(*) FROM mail_outbox WHERE purpose=? AND state_name='Simulated'", id)
        );
        var stop = db.one("SELECT stop_key FROM subscribers").get("stopKey");
        ok("/newsletter/unsubscribe", Map.of("token", stop), null);
        assertEquals(400, call("/newsletter/confirm", Map.of("token", token), null).statusCode());
        String next = ok(ST + "news", campaign, admin)
            .get("id")
            .asText();
        news.deliver();
        assertEquals(0, db.count("SELECT COUNT(*) FROM mail_outbox WHERE purpose=?", next));
        assertFalse(
            ok(ST + "news", null, admin)
                .toString()
                .contains(token)
        );
    }

    @Test
    void allReportsUseSafeProjectionsAndVendorScope() throws Exception {
        order("COD");
        String vendor = ok("/staff/login", Map.of("vendorId", "padma", "password", shopPassword), null).get("token").asText();
        var list = ok("/staff/reports", null, admin);
        assertEquals(25, list.size());
        for (var s : list) {
            String report = "/staff/reports/" + s.path("id").asText();
            var r = ok(report, null, admin);
            assertTrue(r.path("rows").isArray());
            assertFalse(
                r.toString().matches("(?s).*(receiptToken|passwordHash|requestKey|stopKey|confirmKey).*")
            );
        }
        assertEquals(2, ok("/staff/reports/inventory", null, vendor).path("rows").size());
        assertEquals(4, ok("/staff/reports", null, vendor).size());
        for (String path : List.of(
            "/staff/reports/payroll",
            ST + "books",
            ST + "team",
            ST + "documents",
            ST + "news",
            ST + "backups",
            "/desk"
        ))
            assertEquals(403, call(path, null, vendor).statusCode(), path);
        assertEquals(
            400,
            call("/staff/reports/orders?from=2024-12-31&to=2024-01-01", null, admin).statusCode()
        );
    }

    @Test
    void encryptedSnapshotsVerifyAndRetentionNeverDeletesTheNewest() throws Exception {
        ok(ST + "backups/plan", Map.of("backupAuto", true, "backupHours", 24, "backupKeep", 1), admin);
        context.getBean(BackupServiceImpl.class).schedule();
        context.getBean(BackupServiceImpl.class).schedule();
        assertEquals(
            1,
            db.count("SELECT COUNT(*) FROM backup_runs WHERE trigger_kind='Automatic' AND state_name='Ready'")
        );
        ok("/staff/products", db.one("SELECT * FROM fruits WHERE id='mango'"), admin);
        customerFixture();
        var v = ok(VOUCHERS, terms("Fixed", 55, 0, 0, 1), admin);
        var o = ok("/orders", withCoupon(v, "COD", List.of(item("mango", 1))), null);
        String id = ok(ST + "backups", Map.of(), admin)
            .get("id")
            .asText();
        assertEquals(1, db.count("SELECT COUNT(*) FROM backup_runs WHERE state_name='Ready'"));
        assertEquals(1, db.count("SELECT COUNT(*) FROM backup_runs WHERE state_name='Expired'"));
        String path = ST + "backups/" + id;
        assertEquals(401, call(path, null, null).statusCode());
        var req = HttpRequest.newBuilder(URI.create(base + path))
            .header("Authorization", "Bearer " + admin)
            .GET()
            .build();
        var resp = client.send(req, HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, resp.statusCode());
        var bytes = resp.body();
        String sha = HexFormat.of().formatHex(
            java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        );
        assertEquals(sha, db.one("SELECT sha256 FROM backup_runs WHERE id=?", id).get("sha256"));
        var key = Base64.getDecoder().decode(
            java.nio.file.Files.readString(backupDir.resolve("demo.key")).strip()
        );
        var cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(
            javax.crypto.Cipher.DECRYPT_MODE,
            new javax.crypto.spec.SecretKeySpec(key, "AES"),
            new javax.crypto.spec.GCMParameterSpec(128, bytes, 6, 12)
        );
        var entries = new HashMap<String, byte[]>();
        try (
            var z = new java.util.zip.ZipInputStream(
                new java.io.ByteArrayInputStream(cipher.doFinal(bytes, 18, bytes.length - 18))
            )
        ) {
            for (var e = z.getNextEntry(); e != null; e = z.getNextEntry()) entries.put(
                e.getName(),
                z.readAllBytes()
            );
        }
        assertEquals(
            SnapshotWriter.TABLES.size(),
            json.readTree(entries.get("manifest.json")).get("tables").size()
        );
        assertTrue(entries.containsKey("project.zip"));
        var editor = java.util.stream.StreamSupport.stream(json.readTree(entries.get("tables/audit_actors.json")).spliterator(),false)
            .filter(a -> "MANAGER".equals(a.path("role_name").asText())).findFirst().orElseThrow();
        assertEquals("MANAGER", editor.get("role_name").asText());
        assertEquals(3, editor.size()); // actor ID, role, subject only: not a session or credential
        var edit = json.readTree(entries.get("tables/inventory_edits.json")).get(0);
        assertEquals(editor.get("actor_id"), edit.get("created_by"));
        assertEquals("mango", edit.get("product_id").asText());
        assertEquals(
            1,
            json.readTree(entries.get("tables/customer_coupons.json")).at("/0/used_count").asInt()
        );
        assertEquals(
            55,
            json.readTree(entries.get("tables/coupon_redemptions.json")).at("/0/discount_amount").asInt()
        );
        assertEquals(o.get("id"), json.readTree(entries.get("tables/market_orders.json")).get(0).get("id"));
    }

    static final String VOUCHERS = "/staff/customers/01700000000/coupons";

    void customerFixture() {
        db.write(
            "INSERT INTO customers VALUES('01700000000','Returning buyer','House 12, Test Road','Dhanmondi')"
        );
    }

    Map<String, Object> terms(String kind, int value, int min, int cap, int uses) {
        return new HashMap<>(
            Map.of(
                "kind",
                kind,
                "faceValue",
                value,
                "minSubtotal",
                min,
                "maxDiscount",
                cap,
                "useLimit",
                uses,
                "startsOn",
                MarketRules.today().toString(),
                "endsOn",
                MarketRules.today().toString()
            )
        );
    }

    Map<String, Object> withCoupon(JsonNode voucher, String method, List<Map<String, Object>> items) {
        var b = basket(method, items);
        b.put("couponCode", voucher.get("redeemCode").asText().toLowerCase(Locale.ROOT));
        return b;
    }

    int used(JsonNode v) {
        return db.count("SELECT used_count FROM customer_coupons WHERE id=?", v.get("id").asText());
    }

    @Test
    void privateCouponsRequireManagerMobileAndSecret() throws Exception {
        customerFixture();
        var t = terms("Percent", 7, 180, 0, 1);
        String vendor = ok("/staff/login", Map.of("vendorId", "padma", "password", shopPassword), null).get("token").asText();
        assertEquals(401, call(VOUCHERS, null, null).statusCode());
        assertEquals(403, call(VOUCHERS, null, vendor).statusCode());
        assertEquals(403, call(VOUCHERS, t, vendor).statusCode());
        t.put("faceValue", 101);
        assertEquals(400, call(VOUCHERS, t, admin).statusCode());
        t.put("faceValue", 7);
        var v = ok(VOUCHERS, t, admin);
        var code = v.get("redeemCode").asText();
        assertTrue(code.matches("ZC-[0-9A-F]{20}"));
        assertEquals(code, ok(VOUCHERS, null, admin).at("/0/redeemCode").asText());
        var b = withCoupon(v, "COD", List.of(item("mango", 1)));
        var toggle = "/staff/coupons/" + v.get("id").asText() + "/state";
        assertEquals(403, call(toggle, Map.of("enabled", false), vendor).statusCode());
        b.put("phone", "01711111111");
        var other = call("/coupons/preview", b, null);
        assertEquals(400, other.statusCode());
        assertEquals(400, call("/orders", b, null).statusCode());
        b.put("phone", "+880 1700-000000");
        b.put("couponCode", "FP-BAD");
        assertEquals(
            json.readTree(other.body()).get("message"),
            json.readTree(call("/coupons/preview", b, null).body()).get("message")
        );
        b.put("couponCode", code);
        b.put("discount", 999999);
        b.put("subtotal", 999999);
        assertEquals(12, ok("/coupons/preview", b, null).get("discount").asInt()); // floor(180 * .07)
        assertEquals(0, used(v));
        ok(toggle, Map.of("enabled", false), admin);
        assertEquals(400, call("/orders", b, null).statusCode());
        ok(toggle, Map.of("enabled", true), admin);
        b.put("expectedTotal", 1);
        assertEquals(400, call("/orders", b, null).statusCode());
        assertEquals(0, used(v));
        assertEquals(85, stock("mango"));
        b.put("expectedTotal", 228);
        var order = ok("/orders", b, null);
        assertEquals(228, order.get("total").asInt());
        assertFalse(order.toString().contains(code));
        assertFalse(ok("/store", null, null).toString().contains(code));
        var vendOrder = ok("/staff/workspace", null, vendor).at("/orders/0");
        assertFalse(vendOrder.has("discount"));
        assertEquals(180, vendOrder.path("total").asInt());
    }

    @Test
    void couponIssuedBeforeTheRenameStillAppliesAtCheckout() throws Exception {
        customerFixture();
        var voucher = ok(VOUCHERS, terms("Fixed", 40, 0, 0, 1), admin);
        String issuedCode = "FP-" + voucher.get("redeemCode").asText().substring(3);
        db.write("UPDATE customer_coupons SET redeem_code=? WHERE id=?", issuedCode, voucher.get("id").asText());
        var basket = basket("COD", List.of(item("mango", 1)));
        basket.put("couponCode", issuedCode);
        var order = ok("/orders", basket, null);
        assertEquals(40, order.path("discount").asInt());
        assertEquals(1, used(voucher));
    }

    @Test
    void futureExpiredAndBelowMinimumCouponsCannotReserveStock() throws Exception {
        customerFixture();
        var t = terms("Fixed", 80, 181, 0, 1);
        var tomorrow = MarketRules.today().plusDays(1).toString();
        t.put("startsOn", tomorrow);
        assertEquals(400, call(VOUCHERS, t, admin).statusCode());
        t.put("endsOn", tomorrow);
        var v = ok(VOUCHERS, t, admin);
        var b = withCoupon(v, "COD", List.of(item("mango", 2)));
        assertEquals(400, call("/orders", b, null).statusCode());
        db.write(
            "UPDATE customer_coupons SET starts_on=?,ends_on=?",
            MarketRules.today().minusDays(2),
            MarketRules.today().minusDays(1)
        );
        assertEquals(400, call("/coupons/preview", b, null).statusCode());
        assertEquals(400, call("/orders", b, null).statusCode());
        db.write("UPDATE customer_coupons SET ends_on=?", MarketRules.today());
        b.put("items", List.of(item("mango", 1)));
        assertEquals(400, call("/orders", b, null).statusCode());
        assertEquals(85, stock("mango"));
        assertEquals(0, used(v));
    }

    @Test
    void couponLastUseIsAtomicAndCancellationRestoresOnlyOnce() throws Exception {
        customerFixture();
        var v = ok(VOUCHERS, terms("Fixed", 40, 0, 0, 1), admin);
        var a = withCoupon(v, "COD", List.of(item("mango", 1)));
        var b = withCoupon(v, "COD", List.of(item("mango", 1)));
        var pool = Executors.newFixedThreadPool(2);
        try {
            var raced = pool.invokeAll(
                List.<Callable<HttpResponse<String>>>of(
                    () -> call("/orders", a, null),
                    () -> call("/orders", b, null)
                )
            );
            var first = raced.get(0).get();
            var second = raced.get(1).get();
            assertEquals(Set.of(201, 400), new HashSet<>(List.of(first.statusCode(), second.statusCode())));
            var winner = first.statusCode() == 201 ? a : b;
            var o = ok("/orders", winner, null);
            var id = o.get("id").asText();
            assertEquals(1, used(v));
            assertEquals(84, stock("mango"));
            for (int i = 0; i < 2; i++) ok(
                "/staff/orders/" + id + "/status",
                Map.of("status", "Cancelled"),
                admin
            );
            assertEquals(0, used(v));
            assertEquals(85, stock("mango"));
            var cancelled = ok("/orders", winner, null); // also a transport replay after cancellation
            assertEquals("Cancelled", cancelled.get("status").asText());
            assertEquals(40, cancelled.get("discount").asInt());
            var next = ok("/orders", first.statusCode() == 201 ? b : a, null);
            assertNotEquals(id, next.get("id").asText());
            assertEquals(1, used(v));
            assertEquals(2, db.count("SELECT COUNT(*) FROM coupon_redemptions"));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void cappedCouponFlowsThroughPrepaymentInvoiceReportsAndVendorPayable() throws Exception {
        customerFixture();
        var v = ok(VOUCHERS, terms("Percent", 15, 680, 80, 2), admin);
        var b = withCoupon(v, "Online", List.of(item("mango", 2), item("strawberry", 1)));
        assertEquals(660, ok("/coupons/preview", b, null).get("total").asInt());
        var o = ok("/orders", b, null);
        String id = o.get("id").asText();
        assertEquals(680, o.get("subtotal").asInt());
        assertEquals(80, o.get("discount").asInt());
        var token = Map.of("token", o.get("receiptToken").asText());
        for (int i = 0; i < 2; i++) ok("/payments/" + id + "/demo-confirm", token, null);
        net("2100", "-660");
        net("1010", "660");
        net("5300", "0");
        ok("/staff/coupons/" + v.get("id").asText() + "/state", Map.of("enabled", false), admin);
        deliver(id);
        net("2100", "0");
        net("5300", "80");
        net("2000", "-612");
        net("4100", "-68");
        net("4200", "-60");
        assertEquals(0, db.count("SELECT SUM(debit-credit) FROM gl_lines"));
        var receipt = ok("/orders/track", Map.of("id", id, "phone", "01700000000"), null);
        assertEquals(80, receipt.at("/invoice/discount").asInt());
        assertEquals(660, receipt.at("/invoice/total").asInt());
        for (String report : List.of("orders", "invoice")) {
            var row = ok("/staff/reports/" + report, null, admin).at("/rows/0");
            assertEquals(680, row.get("subtotal").asInt());
            assertEquals(80, row.get("discount").asInt());
            assertEquals(660, row.get("total").asInt());
        }
    }

    @Test
    void fullVoucherPreservesGrossFreeShippingAndNeverChargesZeroOnline() throws Exception {
        customerFixture();
        var c = config();
        c.put("vendorMode", "Single");
        c.put("singleShop", "padma");
        ok("/staff/settings", c, admin);
        var v = ok(VOUCHERS, terms("Fixed", 3000, 0, 0, 1), admin);
        var b = withCoupon(v, "Online", List.of(item("mango", 9)));
        var pre = ok("/coupons/preview", b, null);
        assertEquals(1620, pre.get("discount").asInt());
        assertEquals(0, pre.get("delivery").asInt());
        assertEquals(0, pre.get("total").asInt());
        assertEquals(400, call("/orders", b, null).statusCode());
        assertEquals(0, used(v));
        b.put("paymentMethod", "COD");
        var o = ok("/orders", b, null);
        deliver(o.get("id").asText());
        net("1000", "0");
        net("4000", "-1620");
        net("5300", "1620");
        net("2000", "0");
    }

    @Test
    void providerTargetsFailClosedAndNeverTurnASandboxSaleIntoRealDispatch() {
        var sandbox = new ProviderRoutes("sandbox", "sandbox");
        assertEquals("https://sandbox.sslcommerz.com", sandbox.base("sslcommerz"));
        assertEquals("https://sandbox.redx.com.bd/v1.0.0-beta", sandbox.base("redx"));
        assertEquals("https://courier-api-sandbox.pathao.com/aladdin/api/v1", sandbox.base("pathao"));
        assertThrows(RuntimeException.class, () -> sandbox.base("steadfast"));
        var invalid = new ProviderRoutes("oops", "disabled");
        assertThrows(RuntimeException.class, () -> invalid.base("sslcommerz"));
        assertThrows(RuntimeException.class, () -> invalid.base("redx"));
        var production = new ProviderRoutes("production", "production");
        assertThrows(RuntimeException.class, () -> production.checkPayment("sandbox"));
        assertThrows(RuntimeException.class, () -> production.checkShipment("redx", "sandbox"));
        assertThrows(RuntimeException.class, () -> sandbox.checkShipment("pathao", "demo"));
    }

    @Test
    void validatorMustMatchDiscountedTotalOrderCurrencyAndLowRisk() {
        var order = Map.<String, Object>of("id", "fixture-order", "total", 660);
        var response = new HashMap<String, Object>(
            Map.of(
                "status",
                "VALID",
                "risk_level",
                "0",
                "tran_id",
                "fixture-order",
                "amount",
                "660.00",
                "currency",
                "BDT"
            )
        );
        assertTrue(Connections.matchesPayment(order, response));
        for (var wrong : Map.of(
            "status",
            "FAILED",
            "risk_level",
            "1",
            "tran_id",
            "other-order",
            "amount",
            "740.00",
            "currency",
            "USD"
        ).entrySet()) {
            var v = new HashMap<>(response);
            v.put(wrong.getKey(), wrong.getValue());
            assertFalse(Connections.matchesPayment(order, v));
        }
        response.remove("risk_level");
        assertFalse(Connections.matchesPayment(order, response));
    }

    @Test
    void stagingMailAllowlistAndAcknowledgementAreNotMailboxDelivery() throws Exception {
        var news = new NewsletterServiceImpl(
            db,
            context.getBean(RequestLimiter.class),
            true,
            context.getBean(org.springframework.transaction.support.TransactionTemplate.class),
            json,
            "",
            "",
            "",
            "operator@example.test",
            false
        );
        assertTrue(news.permitted("Operator@Example.Test"));
        assertFalse(news.permitted("other@example.test"));
        assertTrue(news.accepted(200, "{\"id\":\"test-acknowledgement\"}"));
        assertFalse(news.accepted(200, "{}"));
        assertFalse(news.accepted(429, "{}"));
    }

    @Test
    void signedBearerNeedsALiveSessionAndExpiresOnTheClock() throws Exception {
        var grant = ok("/staff/login", Map.of("vendorId", "padma", "role", "Manager", "password", shopPassword), null);
        String token = grant.get("token").asText();
        var claims = JWT.decode(token); // Inspect the wire contract; only the server's verifier grants access.
        assertEquals("Bearer", grant.path("tokenType").asText());
        assertEquals("HS256", claims.getAlgorithm());
        assertEquals("zcommerce", claims.getIssuer());
        assertEquals(List.of("zcommerce-staff"), claims.getAudience());
        assertEquals("padma", claims.getSubject());
        assertEquals(StaffRole.VENDOR.name(), claims.getClaim("role").asString());
        assertNotNull(UUID.fromString(claims.getId()));
        assertEquals(Duration.ofHours(8), Duration.between(claims.getIssuedAtAsInstant(), claims.getExpiresAtAsInstant()));
        assertEquals(403, call("/staff/customers", null, token).statusCode());
        assertEquals(401, call("/staff/products", null, "not-a-jwt").statusCode());
        var thread = ok("/support", Map.of(), null);
        assertEquals(401, call("/desk", null, thread.get("token").asText()).statusCode());
        assertEquals(404, call("/support/" + thread.get("id").asText(), null, token).statusCode());
        String second = ok("/staff/login", Map.of("vendorId", "padma", "password", shopPassword), null).get("token").asText();
        ok("/staff/logout", Map.of(), token);
        assertEquals(401, call("/staff/products", null, token).statusCode()); // signed, not expired, but revoked
        assertEquals(200, call("/staff/products", null, second).statusCode());
        context.getBean(FixtureTime.class).advance(Duration.ofHours(8));
        assertEquals(401, call("/staff/products", null, second).statusCode());
        assertEquals(401, call("/staff/workspace", null, admin).statusCode());
    }

    @Test
    void normalProfileLoginChecksRealManagerAndHashedVendorCredentials() throws Exception {
        var accounts = context.getBean(StaffAccountRepository.class);
        var sessions = context.getBean(StaffSessions.class);
        var limiter = context.getBean(RequestLimiter.class);
        String pass = UUID.randomUUID().toString(), shopPass = UUID.randomUUID().toString();
        var service = new AuthenticationServiceImpl(context.getBean(com.zeronotzeroit.zcommerce.access.repository.AccessUserRepository.class), context.getBean(com.zeronotzeroit.zcommerce.config.BootstrapAdmin.class), accounts, sessions, limiter, pass);
        assertThrows(IllegalStateException.class, () -> new AuthenticationServiceImpl(context.getBean(com.zeronotzeroit.zcommerce.access.repository.AccessUserRepository.class), context.getBean(com.zeronotzeroit.zcommerce.config.BootstrapAdmin.class), accounts, sessions, limiter, ""));
        assertEquals(401, assertThrows(ResponseStatusException.class,
            () -> service.login(Map.of("password", "wrong"), "fixture")).getStatusCode().value());
        var manager = service.login(Map.of("password", pass), "fixture");
        var shop = db.one("SELECT id,name,bio,location,active FROM shops WHERE id='padma'");
        shop.put("password", shopPass);
        ok("/staff/vendors", shop, manager.token());
        assertEquals(401, assertThrows(ResponseStatusException.class,
            () -> service.login(Map.of("vendorId", "padma", "password", "wrong"), "fixture")).getStatusCode().value());
        var vendor = service.login(Map.of("vendorId", "padma", "password", shopPass), "fixture");
        assertEquals(200, call("/staff/orders", null, vendor.token()).statusCode());
        assertEquals(403, call("/staff/customers", null, vendor.token()).statusCode());
    }

    @Test
    void credentialChangesAndPausingAShopRevokeEveryVendorSession() throws Exception {
        Map<String, Object> login = new HashMap<>(Map.of("vendorId", "padma", "password", shopPassword));
        String first = ok("/staff/login", login, null).get("token").asText();
        String second = ok("/staff/login", login, null).get("token").asText();
        var vendor = db.one("SELECT id,name,bio,location,active FROM shops WHERE id='padma'");
        vendor.put("password", "only-a-test-fixture");
        ok("/staff/vendors", vendor, admin);
        assertEquals(401, call("/staff/orders", null, first).statusCode());
        assertEquals(401, call("/staff/orders", null, second).statusCode());
        login.put("password", vendor.get("password"));
        String third = ok("/staff/login", login, null).get("token").asText();
        vendor.remove("password");
        vendor.put("active", false);
        ok("/staff/vendors", vendor, admin);
        assertEquals(401, call("/staff/login", login, null).statusCode());
        vendor.put("active", true);
        ok("/staff/vendors", vendor, admin);
        assertEquals(401, call("/staff/orders", null, third).statusCode());
    }

    @Test
    void catalogPagesHaveStableBoundariesAndCountOnlyVisibleMatches() throws Exception {
        var defaults = ok("/products", null, null);
        assertEquals(0, defaults.path("page").asInt());
        assertEquals(25, defaults.path("size").asInt());
        assertEquals(ok("/store", null, null).get("products"), defaults.get("content"));
        var first = ok("/products?size=3", null, null);
        assertEquals(10, first.path("totalElements").asInt());
        assertEquals(4, first.path("totalPages").asInt());
        assertEquals(3, first.path("content").size());
        assertTrue(first.path("hasNext").asBoolean());
        assertFalse(first.path("hasPrevious").asBoolean());
        var seen = new HashSet<String>();
        for (int i = 0; i < 4; i++) {
            var result = ok("/products?size=3&page=" + i, null, null);
            for (var row : result.get("content")) assertTrue(seen.add(row.get("id").asText()));
            assertEquals(i < 3, result.get("hasNext").asBoolean());
        }
        assertEquals(10, seen.size());
        assertEquals(0, ok("/products?size=3&page=4", null, null).get("content").size());
        for (String invalid : List.of("page=-1", "size=0", "page=no", "size=101", "page=100001"))
            assertEquals(400, call("/products?" + invalid, null, null).statusCode(), invalid);
        assertEquals(1, ok("/products?q=Himsagar", null, null).get("totalElements").asInt());
        db.write("UPDATE fruits SET listed=false WHERE id='mango'");
        assertEquals(0, ok("/products?q=Himsagar", null, null).get("totalElements").asInt());
        var cfg = config();
        cfg.put("vendorMode", "Single");
        cfg.put("singleShop", "padma");
        ok("/staff/settings", cfg, admin);
        assertEquals(1, ok("/products", null, null).get("totalElements").asInt());
    }

    @Test
    void privateCollectionCountsQueriesAndLinesUseTheSameStaffScope() throws Exception {
        String vendor = ok("/staff/login", Map.of("vendorId", "padma", "password", shopPassword), null).get("token").asText();
        var both = order("COD");
        var other = basket("COD", List.of(item("strawberry", 1)));
        other.put("phone", "01800000000");
        other.put("name", "Second Buyer");
        ok("/orders", other, null);
        assertEquals(401, call("/staff/orders", null, null).statusCode());
        var p = ok("/staff/orders?size=1&vendorId=other", null, vendor);
        assertEquals(1, p.get("totalElements").asInt());
        assertEquals(both.get("id"), p.at("/content/0/id"));
        assertEquals(1, p.at("/content/0/items").size());
        assertEquals(360, p.at("/content/0/total").asInt());
        assertFalse(p.at("/content/0").has("receiptToken"));
        assertEquals(0, ok("/staff/orders?q=Second", null, vendor).get("totalElements").asInt());
        assertEquals(1, ok("/staff/orders?q=Second&status=Placed", null, admin).get("totalElements").asInt());
        assertEquals(0, ok("/staff/orders?status=Delivered", null, admin).get("totalElements").asInt());
        assertEquals(2, ok("/staff/customers?size=1&page=1", null, admin).get("totalPages").asInt());
        assertEquals("Second Buyer", ok("/staff/customers?q=01800000000", null, admin).at("/content/0/name").asText());
        assertEquals(403, call("/staff/customers", null, vendor).statusCode());
        assertEquals(2, ok("/staff/products?size=1", null, vendor).get("totalElements").asInt());
        assertEquals(1, ok("/staff/vendors", null, vendor).get("totalElements").asInt());
        var repForm = employee();
        ok(ST + "team", repForm, admin);
        String rep = ok("/desk/login", repForm, null).get("token").asText();
        for (String path : List.of("orders", "products", "vendors", "customers", "inventory-audits"))
            assertEquals(403, call("/staff/" + path, null, rep).statusCode(), path);
    }

    @Test
    void inventoryAuditUsesVerifiedActorsAndPreservesCreationOnUpdate() throws Exception {
        var product = db.one("SELECT * FROM fruits WHERE id='mango'");
        product.put("createdBy", -10);
        product.put("updateBy", -20);
        ok("/staff/products", product, admin);
        int creator = db.count("SELECT actor_id FROM audit_actors WHERE role_name='MANAGER' AND subject_id='manager'");
        var first = ok("/staff/inventory-audits", null, admin).at("/content/0");
        assertNotNull(UUID.fromString(first.path("id").asText()));
        assertEquals(creator, first.path("createdBy").asInt());
        assertEquals(creator, first.path("updateBy").asInt());
        assertEquals(1, first.path("revision").asInt());
        assertTrue(first.path("isActive").asBoolean());
        String vendor = ok("/staff/login", Map.of("vendorId", "padma", "password", shopPassword), null).get("token").asText();
        product.put("listed", false);
        ok("/staff/products", product, vendor);
        int editor = db.count("SELECT actor_id FROM audit_actors WHERE role_name='VENDOR' AND subject_id='padma'");
        var updated = ok("/staff/inventory-audits?size=1", null, admin).at("/content/0");
        assertNotEquals(creator, editor);
        assertEquals(first.get("id"), updated.get("id"));
        assertEquals(first.get("createdBy"), updated.get("createdBy"));
        assertEquals(first.get("createdAt"), updated.get("createdAt"));
        assertEquals(editor, updated.path("updateBy").asInt());
        assertTrue(java.time.LocalDateTime.parse(updated.get("updateAt").asText())
            .isAfter(java.time.LocalDateTime.parse(first.get("updateAt").asText())));
        assertEquals(2, updated.path("revision").asInt());
        assertTrue(updated.get("isActive").asBoolean()); // Audit metadata still exists when the product is unlisted.
        assertFalse(Inputs.yes(db.one("SELECT listed FROM fruits WHERE id='mango'"), "listed"));
        assertEquals(403, call("/staff/inventory-audits", null, vendor).statusCode());
        product.put("previousStock", 0);
        assertEquals(400, call("/staff/products", product, vendor).statusCode());
        assertEquals(2, db.count("SELECT revision_no FROM inventory_edits WHERE product_id='mango'"));
    }

    @Test
    void concurrentEditsSerializeTheFirstAuditRevisionWithTheProduct() throws Exception {
        var product = db.one("SELECT * FROM fruits WHERE id='mango'");
        var pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> update = () -> call("/staff/products", product, admin).statusCode();
            for (var result : pool.invokeAll(List.of(update, update))) assertEquals(200, result.get());
            assertEquals(2, db.count("SELECT revision_no FROM inventory_edits WHERE product_id='mango'"));
        } finally {
            pool.shutdownNow();
        }
    }
}
