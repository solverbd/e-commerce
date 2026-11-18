package com.fruitpop.market;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;

/** Real HTTP tests; run on an isolated H2 database or MYSQL_TEST_URL ending in /fruitpop_test. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MarketIntegrationTest {

    ServletWebServerApplicationContext context;
    Data db;
    String base, admin;
    ObjectMapper json;
    final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @BeforeAll
    void start() {
        String url = System.getenv().getOrDefault(
            "MYSQL_TEST_URL",
            "jdbc:h2:mem:test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=UNIT"
        );
        if (
            !url.startsWith("jdbc:h2:mem:") && !url.matches("jdbc:mysql://[^/]+/fruitpop_test(?:\\?.*)?")
        ) throw new IllegalArgumentException("Use an isolated fruitpop_test database.");
        context = (ServletWebServerApplicationContext) new SpringApplicationBuilder(
            MarketApplication.class
        ).run(
            "--spring.profiles.active=demo",
            "--server.port=0",
            "--server.address=127.0.0.1",
            "--spring.datasource.url=" + url,
            "--spring.datasource.username=" + System.getenv().getOrDefault("MYSQL_TEST_USER", "sa"),
            "--spring.datasource.password=" + System.getenv().getOrDefault("MYSQL_TEST_PASSWORD", ""),
            "--spring.main.banner-mode=off",
            "--logging.level.root=WARN"
        );
        base = "http://127.0.0.1:" + context.getWebServer().getPort() + "/api";
        db = context.getBean(Data.class);
        json = context.getBean(ObjectMapper.class);
    }

    @BeforeEach
    void reset() throws Exception {
        // Never run against a production database. Test fixtures live only in the isolated database above.
        for (String t : List.of(
            "shipments",
            "integration_events",
            "order_lines",
            "market_orders",
            "customers",
            "fruits",
            "shops",
            "integrations",
            "site_settings",
            "market_visits"
        ))
            db.write("DELETE FROM " + t);
        context.getBean(MarketSeed.class).run(null);
        var access = context.getBean(StaffAccess.class);
        access.windows.clear();
        access.sessions.clear();
        admin = ok("/staff/login", Map.of(), null).path("token").asText();
    }

    @AfterAll
    void stop() {
        if (context != null) context.close();
    }

    HttpResponse<String> call(String path, Object body, String token) throws Exception {
        var b = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(15));
        if (body == null) b.GET();
        else b.header("Content-Type", "application/json").POST(
            HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))
        );
        if (token != null) b.header("Authorization", "Bearer " + token);
        return client.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    JsonNode ok(String path, Object body, String token) throws Exception {
        var response = call(path, body, token);
        assertTrue(
            response.statusCode() >= 200 && response.statusCode() < 300,
            () -> path + " returned " + response.statusCode() + ": " + response.body()
        );
        return json.readTree(response.body());
    }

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
        String token = ok("/staff/login", Map.of("vendorId", "padma"), null).path("token").asText();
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
        for (String courier : Data.COURIERS) {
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
        var a = order("COD");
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
}
