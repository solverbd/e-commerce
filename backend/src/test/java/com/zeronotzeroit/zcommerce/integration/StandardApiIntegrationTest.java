package com.zeronotzeroit.zcommerce.integration;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.zeronotzeroit.zcommerce.testing.FixtureTime;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Real HTTP, real credentials (not demo), isolated DB, no external providers. */
class StandardApiIntegrationTest extends MarketHttpFixture {
    @Override boolean demoFixture() { return false; }

    private JsonNode v1(String method, String path, Object body, String token, int expected) throws Exception {
        var response = http(method, "/v1" + path, body, token);
        assertEquals(expected, response.statusCode(), method + " " + path);
        var dto = json.readTree(response.body());
        assertEquals(expected, dto.path("statusCode").asInt());
        assertEquals(HttpStatus.valueOf(expected).getReasonPhrase(), dto.path("status").asText());
        assertTrue(dto.path("timestamp").isIntegralNumber());
        assertFalse(dto.path("message").asText().isEmpty());
        if (expected >= 400) assertFalse(dto.has("content"));
        return dto;
    }
    private String vendor(String id) throws Exception {
        var shop = db.one("SELECT id,name,location,bio,active FROM shops WHERE id=?", id);
        String password = " " + UUID.randomUUID() + " ";
        shop.put("password", password);
        v1("POST", "/staff/vendors", shop, admin, 200);
        return v1("POST", "/auth/login", Map.of("username", id, "password", password), null, 200).at("/content/token").asText();
    }
    private String representative() throws Exception {
        var credentials = Map.of("username", "fixture@example.test", "password", UUID.randomUUID().toString());
        v1("POST", "/staff/studio/team", Map.of("name", "Desk Agent", "email", credentials.get("username"),
            "designation", "Representative", "department", "Care", "active", true, "salary", 100,
            "joinedOn", "2024-01-01", "supportAgent", true, "password", credentials.get("password")), admin, 200);
        return v1("POST", "/auth/desk/login", credentials, null, 200).at("/content/token").asText();
    }

    private JsonNode orderOne(String productId) throws Exception {
        var sale = Map.of("requestKey", UUID.randomUUID().toString(), "name", "API buyer", "phone", "01700000001",
            "address", "House 12, Test Road", "area", "Dhanmondi", "paymentMethod", "COD",
            "items", List.of(Map.of("productId", productId, "quantity", 1)));
        return v1("POST", "/orders", sale, null, 201).get("content");
    }

    @Test void allLegacyBusinessRoutesHaveAVersionedCounterpart() {
        var routes = new HashSet<String>();
        context.getBean(RequestMappingHandlerMapping.class).getHandlerMethods().forEach((mapping, handler) -> {
            for (String path : mapping.getPatternValues()) for (var method : mapping.getMethodsCondition().getMethods()) {
                routes.add(method + " " + path);
            }
        });
        var renamed = Map.of("POST /api/staff/login", "POST /api/v1/auth/login", "POST /api/desk/login", "POST /api/v1/auth/desk/login",
            "POST /api/staff/logout", "POST /api/v1/auth/logout", "POST /api/staff/products", "POST /api/v1/product/create");
        for (String route : routes) {
            if (route.contains(" /api/") && !route.contains(" /api/v1/"))
                assertTrue(routes.contains(renamed.getOrDefault(route, route.replace(" /api/", " /api/v1/"))), route);
        }
        assertTrue(routes.contains("PUT /api/v1/product/update/{id}"));
        assertTrue(routes.contains("DELETE /api/v1/product/delete/{id}"));
    }

    @Test void realLoginPreservesExactSecretsAndRevocationAcrossApiVersions() throws Exception {
        var invalid = v1("POST", "/auth/login", Map.of("password", managerPassword), null, 400);
        assertEquals("username", invalid.at("/errorResponseDTO/0/field").asText());
        assertFalse(invalid.toString().contains(managerPassword));
        v1("POST", "/auth/login", Map.of("username", "manager", "password", " " + managerPassword), null, 401);
        var grant = v1("POST", "/auth/login", Map.of("username", "manager", "password", managerPassword), null, 200).get("content");
        assertEquals("manager", grant.get("username").asText());
        assertEquals("Manager", grant.get("role").asText());
        String jwt = grant.get("token").asText();
        assertTrue(v1("GET", "/staff/workspace", null, jwt, 200).at("/content/products").isArray());
        ok("/staff/logout", Map.of(), jwt);
        v1("GET", "/product/all-products", null, jwt, 401);
        v1("POST", "/auth/logout", null, admin, 200);
        assertEquals(401, call("/staff/workspace", null, admin).statusCode());

        admin = v1("POST", "/auth/login", Map.of("username", "manager", "password", managerPassword), null, 200).at("/content/token").asText();
        String shop = vendor("padma");
        context.getBean(FixtureTime.class).advance(Duration.ofHours(8));
        v1("GET", "/product/all-products", null, shop, 401);
    }

    @Test void passwordRotationPreservesWhitespaceAndInvalidatesEveryOldShopSession() throws Exception {
        var first = vendor("padma");
        String secret = " " + UUID.randomUUID() + " ";
        var edit = db.one("SELECT id,name,bio,location,active FROM shops WHERE id='padma'");
        edit.put("password", secret);
        v1("POST", "/staff/vendors", edit, admin, 200);
        v1("GET", "/product/all-products", null, first, 401);
        v1("POST", "/auth/login", Map.of("username", "padma", "password", secret.strip()), null, 401);
        var second = v1("POST", "/auth/login", Map.of("username", "padma", "password", secret), null, 200);
        var third = ok("/staff/login", Map.of("vendorId", "padma", "password", secret), null);
        edit.remove("password");
        edit.put("active", false);
        v1("POST", "/staff/vendors", edit, admin, 200);
        v1("GET", "/product/all-products", null, second.at("/content/token").asText(), 401);
        v1("GET", "/product/all-products", null, third.get("token").asText(), 401);
    }

    @Test void productLifecycleIsScopedPagedValidatedAuditedAndNonDestructive() throws Exception {
        String seller = vendor("padma"), other = vendor("berry");
        var edit = db.one("SELECT * FROM fruits WHERE id='mango'");
        edit.put("name", "API Test Mango");
        String id = v1("POST", "/product/create", edit, seller, 201).at("/content/id").asText();
        assertNotEquals("mango", id); // a create never binds the caller's id
        var details = v1("GET", "/product/details/" + id, null, seller, 200).get("content");
        assertEquals("API Test Mango", details.get("name").asText());
        v1("GET", "/product/details/" + id, null, other, 404);
        v1("DELETE", "/product/delete/" + id, null, other, 403);
        var wrongOwner = new HashMap<>(edit);
        wrongOwner.put("vendorId", "berry");
        v1("PUT", "/product/update/" + id, wrongOwner, other, 403);
        var page = v1("GET", "/product/all-products?q=Mango&size=1&page=1", null, seller, 200);
        assertEquals(1, page.get("numberOfElement").asInt());
        assertEquals(2, page.get("rowCount").asInt());
        assertEquals(1, page.at("/pagination/page").asInt());
        var empty = v1("GET", "/product/all-products?size=1&page=99&q=Mango", null, seller, 200);
        assertTrue(empty.get("content").isEmpty());
        assertEquals(2, empty.get("rowCount").asInt());
        v1("GET", "/product/all-products?size=101", null, admin, 400);
        edit.put("price", 0);
        var invalid = v1("PUT", "/product/update/" + id, edit, admin, 400);
        assertEquals("price", invalid.at("/errorResponseDTO/0/field").asText());
        edit.put("price", 1.5);
        v1("PUT", "/product/update/" + id, edit, admin, 400);
        assertEquals(1, db.count("SELECT revision_no FROM inventory_edits WHERE product_id=?", id));
        edit.put("price", 250);
        v1("PUT", "/product/update/missing-id", edit, admin, 404);
        v1("PUT", "/product/update/" + id, edit, admin, 200);
        var order = orderOne(id);
        v1("DELETE", "/product/delete/" + id, null, admin, 200);
        v1("DELETE", "/product/delete/" + id, null, admin, 200);
        assertEquals(0, v1("GET", "/products?q=API%20Test", null, null, 200).get("rowCount").asInt());
        assertEquals(id, v1("GET", "/product/all-products?q=API%20Test&status=Hidden", null, seller, 200).at("/content/0/id").asText());
        var receipt = v1("POST", "/orders/track", Map.of("id", order.get("id").asText(),
            "token", order.get("receiptToken").asText()), null, 200).get("content");
        assertEquals(id, receipt.at("/items/0/productId").asText());
        assertEquals(250, receipt.at("/items/0/price").asInt());
        assertEquals(3, db.count("SELECT revision_no FROM inventory_edits WHERE product_id=?", id));
        assertEquals(1, db.count("SELECT COUNT(*) FROM inventory_edits WHERE created_by<>update_by AND product_id=?", id));
    }

    @Test void publicCapabilityDeskAndWorkspaceHaveSeparatePermissions() throws Exception {
        String rep = representative(), seller = vendor("padma");
        v1("GET", "/desk", null, seller, 403);
        v1("GET", "/product/all-products", null, rep, 403);
        v1("GET", "/staff/studio/backups", null, seller, 403);
        var thread = v1("POST", "/support", Map.of(), null, 200).get("content");
        String id = thread.get("id").asText(), key = thread.get("token").asText();
        v1("GET", "/desk", null, key, 401);
        v1("GET", "/support/" + id, null, rep, 404);
        v1("POST", "/support/" + id, Map.of("handoff", true), key, 200);
        v1("POST", "/desk/" + id, Map.of("text", "Manager reply"), admin, 200);
        v1("GET", "/desk/" + id, null, rep, 403);
        v1("POST", "/desk/" + id, Map.of("close", true), rep, 403);
        assertTrue(v1("GET", "/desk", null, rep, 200).get("content").isEmpty());
        v1("GET", "/support/" + id, null, key, 200);
    }

    @Test void vendorPackOnlyReadsAndUpdatesOrdersContainingItsOwnLines() throws Exception {
        String id = orderOne("mango").get("id").asText();
        String path = "/staff/orders/" + id + "/pack";
        v1("POST", path, Map.of(), vendor("berry"), 404);
        assertEquals(0, db.count("SELECT COUNT(*) FROM order_lines WHERE order_id=? AND packed=true", id));
        v1("POST", path, Map.of(), vendor("padma"), 200);
        assertEquals(1, db.count("SELECT COUNT(*) FROM order_lines WHERE order_id=? AND packed=true", id));
    }

    @Test void legacyRawJsonEmptyResponsesRedirectsAndDownloadsKeepTheirWireFormat() throws Exception {
        var store = ok("/store", null, null);
        assertFalse(store.has("statusCode"));
        assertEquals(store, v1("GET", "/store", null, null, 200).get("content"));
        var visits = http("POST", "/v1/visits", Map.of(), null);
        assertEquals(204, visits.statusCode()); assertTrue(visits.body().isEmpty());
        var redirect = http("POST", "/v1/payments/return/cancel", null, null);
        assertEquals(303, redirect.statusCode()); assertTrue(redirect.body().isEmpty());
        assertEquals("/#track", redirect.headers().firstValue("Location").orElseThrow());
        for (String number : List.of("FP-000000000001", "ZC-000000000002")) {
            var returned = http("POST", "/v1/payments/return/cancel?tran_id=" + number, null, null);
            assertEquals("/#track/" + number, returned.headers().firstValue("Location").orElseThrow());
        }
        String backup = v1("POST", "/staff/studio/backups", Map.of(), admin, 200).at("/content/id").asText();
        var download = HttpRequest.newBuilder(URI.create(base + "/v1/staff/studio/backups/" + backup))
            .header("Authorization", "Bearer " + admin).GET().build();
        var file = client.send(download, HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, file.statusCode());
        assertEquals("attachment; filename=zcommerce-" + backup + ".fpop", file.headers().firstValue("Content-Disposition").orElseThrow());
        assertEquals("application/octet-stream", file.headers().firstValue("Content-Type").orElseThrow());
        assertEquals("FPOP2\n", new String(file.body(), 0, 6, StandardCharsets.US_ASCII));
    }
}
