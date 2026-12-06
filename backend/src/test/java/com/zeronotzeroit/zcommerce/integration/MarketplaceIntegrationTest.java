package com.zeronotzeroit.zcommerce.integration;

import static org.junit.jupiter.api.Assertions.*;

import com.zeronotzeroit.zcommerce.notifications.CommerceEvents;
import com.zeronotzeroit.zcommerce.notifications.OutboxFixture;
import com.zeronotzeroit.zcommerce.utility.MarketRules;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Shopper ownership, shop portals, and transaction-bound notices on the runner-owned MySQL. */
class MarketplaceIntegrationTest extends MarketHttpFixture {

    private static final String BUYERS = "/v1/account";

    private String register(String email) throws Exception {
        var fields = Map.of("email", email, "name", "Test Shopper", "password", UUID.randomUUID().toString());
        var profile = ok(BUYERS + "/register", fields, null).get("content");
        assertFalse(profile.has("passwordHash"));
        return ok(BUYERS + "/login", fields, null).at("/content/token").asText();
    }

    @Test
    void buyerHistoryUsesCheckoutOwnershipNeverTheDeliveryPhoneEmailOrBodyId() throws Exception {
        var guest = order("COD"); // Same delivery phone as both signed-in checkouts.
        String alice = register("alice@example.test"),
            bob = register("bob@example.test");
        String bobId = ok(BUYERS + "/me", null, bob).at("/content/id").asText();
        var b = basket("COD", List.of(item("mango", 1)));
        b.put("buyerId", bobId);
        b.put("email", "bob@example.test");
        var own = ok(BUYERS + "/orders", b, alice).get("content");
        String id = own.get("id").asText();
        assertEquals(id, ok(BUYERS + "/orders", b, alice).at("/content/id").asText());
        assertEquals(409, call(BUYERS + "/orders", b, bob).statusCode());
        assertEquals(409, call("/orders", b, null).statusCode());
        assertEquals(404, call("/orders/track", Map.of("id", id, "phone", b.get("phone")), null).statusCode());
        assertEquals(404, call(BUYERS + "/orders/" + id, null, bob).statusCode());
        assertEquals(404, call(BUYERS + "/orders/" + guest.get("id").asText(), null, alice).statusCode());
        assertEquals(0, ok(BUYERS + "/orders", null, bob).path("rowCount").asInt());
        assertEquals(id, ok(BUYERS + "/orders?size=1", null, alice).at("/content/0/id").asText());
        assertEquals(
            own.get("receiptToken"),
            ok(BUYERS + "/orders/" + id, null, alice).at("/content/receiptToken")
        );
        assertEquals(0, db.count("SELECT COUNT(*) FROM order_notice_contacts")); // A checkout email alone is not consent.
        assertEquals(401, call(BUYERS + "/orders", null, admin).statusCode());
        assertEquals(401, call("/staff/workspace", null, alice).statusCode());
        assertEquals(204, call(BUYERS + "/logout", Map.of(), alice).statusCode());
        assertEquals(401, call(BUYERS + "/me", null, alice).statusCode());
        assertEquals(200, call(BUYERS + "/me", null, bob).statusCode());
    }

    @Test
    void accountHandoffReplyAndCloseAreDurablePrivateEventsNotGuestCapabilities() throws Exception {
        String owner = register("shopper@example.test"),
            other = register("other@example.test");
        var start = ok(BUYERS + "/chats", Map.of(), owner).get("content");
        assertFalse(start.has("token"));
        String id = start.get("id").asText(),
            chat = BUYERS + "/chats/" + id;
        assertEquals(404, call(chat, null, other).statusCode());
        assertEquals(404, call(chat, Map.of("text", "not mine"), other).statusCode());
        assertEquals(404, call("/support/" + id, null, owner).statusCode());
        ok(chat, Map.of("handoff", true), owner);
        ok(chat, Map.of("handoff", true), owner);
        ok(chat, Map.of("text", "Private test text"), owner);
        assertEquals("Test Shopper", ok("/desk", null, admin).at("/0/buyerName").asText());
        ok("/desk/" + id, Map.of("text", "Test desk reply"), admin);
        ok("/desk/" + id, Map.of("close", true), admin);
        assertEquals("Closed", ok(BUYERS + "/chats", null, owner).at("/content/0/stateName").asText());
        assertTrue(ok(chat, null, owner).toString().contains("Test desk reply"));
        assertEquals(
            4,
            db.count(
                "SELECT COUNT(*) FROM commerce_deliveries WHERE channel='Webhook' AND state_name='Preview' AND resource_ref=?",
                id
            )
        );
        var notices = ok("/staff/workspace", null, admin).path("deliveryActivity");
        assertFalse(notices.path("webhookLive").asBoolean());
        assertFalse(notices.toString().contains("Private test text"));
        assertFalse(notices.toString().contains("shopper@example.test"));
    }

    @Test
    void everyOrderStageQueuesOnceAndReceiptsMatchCashNotNewJournals() throws Exception {
        var b = basket("COD", List.of(item("mango", 1)));
        b.put("emailUpdates", true);
        b.put("email", "receipt@example.test");
        var o = ok("/orders", b, null);
        String id = o.get("id").asText(),
            route = "/staff/orders/" + id;
        ok("/orders", b, null);
        ok(route + "/status", Map.of("status", "Confirmed"), admin);
        ok(route + "/status", Map.of("status", "Packed"), admin);
        ok(route + "/dispatch", Map.of("provider", "steadfast"), admin);
        ok(route + "/status", Map.of("status", "Delivered"), admin);
        ok(route + "/status", Map.of("status", "Delivered"), admin);
        var events = db.rows(
            "SELECT event_name,state_name FROM commerce_deliveries WHERE recipient=? AND resource_ref=?",
            "receipt@example.test",
            id
        );
        var names = new HashSet<String>();
        events.forEach(e -> {
            assertEquals("Preview", e.get("stateName"));
            names.add((String) e.get("eventName"));
        });
        assertEquals(6, events.size());
        assertEquals(
            Set.of(
                "order.created",
                "order.confirmed",
                "order.packed",
                "order.dispatched",
                "order.delivered",
                "payment.collected"
            ),
            names
        );
        var codes = Map.of("id", id, "token", o.get("receiptToken").asText());
        var receipt = ok("/orders/track", codes, null).at("/invoice/moneyReceipts/0");
        assertEquals(o.get("total").asInt(), receipt.get("amount").asInt());
        assertEquals("demo", receipt.path("environment").asText()); // simulated COD shipment
        String report = "/v1/staff/reports/receipts";
        assertEquals(receipt.get("number"), ok(report, null, admin).at("/content/rows/0/receiptNo"));
        assertEquals(
            0,
            db.count("SELECT COUNT(*) FROM commerce_deliveries WHERE event_name='report.generated'")
        );
        var key = Map.of("requestKey", UUID.randomUUID().toString());
        ok(report + "/generate", key, admin);
        ok(report + "/generate", key, admin);
        assertEquals(
            1,
            db.count(
                "SELECT COUNT(*) FROM commerce_deliveries WHERE event_name='report.generated' AND state_name='Preview'"
            )
        );
        assertEquals(1, db.count("SELECT COUNT(*) FROM gl_entries WHERE source_ref=?", "delivery:" + id));
        context.getBean(CommerceEvents.class).dispatch();
        assertEquals(
            0,
            db.count(
                "SELECT COUNT(*) FROM commerce_deliveries WHERE state_name IN ('Pending','Sending','Accepted')"
            )
        );
    }

    @Test
    void paymentAndCancellationSendIndependentStagesAndNeverClaimAReversedCollection() throws Exception {
        var b = basket("Online", List.of(item("mango", 1)));
        b.put("emailUpdates", true);
        b.put("email", "pay@example.test");
        var o = ok("/orders", b, null);
        String id = o.get("id").asText();
        var token = Map.of("token", o.get("receiptToken").asText());
        assertFalse(o.has("moneyReceipts"));
        var paid = ok("/payments/" + id + "/demo-confirm", token, null);
        assertEquals(1, paid.get("moneyReceipts").size());
        assertEquals("demo", paid.at("/moneyReceipts/0/environment").asText());
        ok("/payments/" + id + "/demo-confirm", token, null);
        ok("/staff/orders/" + id + "/status", Map.of("status", "Cancelled"), admin);
        assertFalse(ok("/orders/track", Map.of("id", id, "phone", b.get("phone")), null).has("moneyReceipts"));
        var reversed = ok("/staff/reports/receipts", null, admin).at("/rows/0");
        assertEquals(paid.at("/moneyReceipts/0/number"), reversed.get("receiptNo"));
        assertEquals("Reversed", reversed.path("state").asText());
        assertEquals("demo", reversed.path("environment").asText());
        for (String event : List.of("order.created", "payment.received", "order.cancelled"))
            assertEquals(
                1,
                db.count(
                    "SELECT COUNT(*) FROM commerce_deliveries WHERE recipient=? AND event_name=? AND resource_ref=?",
                    "pay@example.test",
                    event,
                    id
                )
            );
    }

    @Test
    void portalsAndLiveSalesPulseStayScopedAcrossModeChanges() throws Exception {
        var credentials = Map.of("username", "padma", "password", shopPassword);
        assertEquals(401, call("/v1/auth/staff-login", credentials, null).statusCode());
        assertEquals(
            401,
            call(
                "/v1/auth/vendor-login",
                Map.of("username", "manager", "password", managerPassword),
                null
            ).statusCode()
        );
        String vendor = ok("/v1/auth/vendor-login", credentials, null).at("/content/token").asText();
        order("COD");
        var pulse = ok("/staff/workspace?view=pulse", null, vendor);
        assertEquals(7, pulse.path("salesPulse").size());
        int sum = 0;
        for (var day : pulse.get("salesPulse")) sum += day.get("amount").asInt();
        assertEquals(360, sum);
        assertEquals(360, pulse.at("/stats/orderValue").asInt());
        assertFalse(pulse.has("customers"));
        assertFalse(pulse.has("deliveryActivity"));
        var cfg = config();
        cfg.put("vendorMode", "Single");
        cfg.put("singleShop", "padma");
        ok("/staff/settings", cfg, admin);
        assertEquals(0, ok("/vendor-directory", null, null).size());
        assertEquals(
            401,
            call("/staff/login", Map.of("vendorId", "padma", "password", shopPassword), null).statusCode()
        );
        cfg.put("vendorMode", "Multi");
        ok("/staff/settings", cfg, admin);
        assertEquals(401, call("/staff/workspace", null, vendor).statusCode()); // idle vendor token must not revive
        assertEquals(200, call("/v1/auth/vendor-login", credentials, null).statusCode());
    }

    @Test
    void deliveryAndCollectionNoticesRollBackIfThePostingFails() throws Exception {
        String id = order("COD").get("id").asText();
        String path = "/staff/orders/" + id;
        ok(path + "/status", Map.of("status", "Confirmed"), admin);
        ok(path + "/dispatch", Map.of("provider", "steadfast"), admin);
        // Force a posting failure after the order state and its collection notice have been written.
        db.write("UPDATE market_policy SET books_closed=? WHERE id=1", MarketRules.today());
        assertEquals(400, call(path + "/status", Map.of("status", "Delivered"), admin).statusCode());
        var order = db.one("SELECT status,payment_status FROM market_orders WHERE id=?", id);
        assertEquals("Dispatched", order.get("status"));
        assertEquals("Due on delivery", order.get("paymentStatus"));
        assertEquals(
            0,
            db.count(
                "SELECT COUNT(*) FROM commerce_deliveries WHERE resource_ref=? AND event_name IN ('payment.collected','order.delivered')",
                id
            )
        );
        assertEquals(0, db.count("SELECT COUNT(*) FROM gl_entries WHERE source_ref=?", "delivery:" + id));
    }

    @Test
    void retryKeepsTheSameEventAndNeverRequeuesPreviewsOrAmbiguousAttempts() {
        var events = OutboxFixture.noNetwork(db);
        String ref = UUID.randomUUID().toString();
        context
            .getBean(TransactionTemplate.class)
            .executeWithoutResult(tx -> {
                // Nothing from this transaction is visible to the real scheduler.
                tx.setRollbackOnly();
                events.business("journal.posted", ref, ref);
                events.business("journal.posted", ref, ref);
                assertEquals(1, db.count("SELECT COUNT(*) FROM commerce_deliveries WHERE resource_ref=?", ref));
                String id = (String) db
                    .one("SELECT id FROM commerce_deliveries WHERE resource_ref=?", ref)
                    .get("id");
                for (String state : List.of(
                    "Pending",
                    "Sending",
                    "Preview",
                    "Needs review",
                    "Accepted",
                    "Skipped"
                )) {
                    db.write("UPDATE commerce_deliveries SET state_name=? WHERE id=?", state, id);
                    assertThrows(ResponseStatusException.class, () -> events.retry(id));
                    assertEquals(
                        state,
                        db.one("SELECT state_name FROM commerce_deliveries WHERE id=?", id).get("stateName")
                    );
                }
                db.write("UPDATE commerce_deliveries SET state_name='Failed' WHERE id=?", id);
                db.write("UPDATE site_settings SET maintenance=true WHERE id=1");
                assertThrows(ResponseStatusException.class, () -> events.retry(id));
                db.write("UPDATE site_settings SET maintenance=false WHERE id=1");
                events.retry(id);
                assertEquals(
                    "Pending",
                    db.one("SELECT state_name FROM commerce_deliveries WHERE id=?", id).get("stateName")
                );
            });
        assertEquals(0, db.count("SELECT COUNT(*) FROM commerce_deliveries WHERE resource_ref=?", ref));
    }
}
