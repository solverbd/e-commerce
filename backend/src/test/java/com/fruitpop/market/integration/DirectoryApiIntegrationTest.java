package com.fruitpop.market.integration;

import static org.junit.jupiter.api.Assertions.*;

import com.fruitpop.market.bootstrap.MarketSeed;
import java.util.*;
import org.junit.jupiter.api.Test;

/** Real login, persisted grants and audit on the same H2/MySQL fixtures as checkout. */
class DirectoryApiIntegrationTest extends MarketHttpFixture {

    @Override
    boolean demoFixture() {
        return false;
    }

    @Override
    boolean directoryFixture() {
        return true;
    }

    private static final String USERS = "/v1/access/users";
    private final String password = UUID.randomUUID().toString();

    private String login(String name, String secret) throws Exception {
        return ok("/v1/auth/login", Map.of("username", name, "password", secret), null)
            .at("/content/token")
            .asText();
    }

    private String root() throws Exception {
        return login("superadmin", rootPassword);
    }

    private Map<String, Object> account(String name, String role, String... grants) {
        return new HashMap<>(
            Map.of(
                "username",
                name,
                "email",
                name + "@example.test",
                "password",
                password,
                "role",
                role,
                "permissions",
                List.of(grants)
            )
        );
    }

    private String create(String who, Map<String, Object> body) throws Exception {
        return ok(USERS, body, who).at("/content/user/userId").asText();
    }

    private int set(String who, String id, boolean active, String... grants) throws Exception {
        return http(
            "PUT",
            USERS + "/" + id + "/permissions",
            Map.of("active", active, "permissions", List.of(grants)),
            who
        ).statusCode();
    }

    @Test
    void normalizedIdentityIsUniquePagedAuditedAndNotAPasswordProjection() throws Exception {
        String root = root(),
            id = create(root, account("Catalog.Editor", "MANAGER", "inventory"));
        var me = ok("/v1/auth/me", null, login("CATALOG.EDITOR", password)).get("content");
        assertEquals(UUID.fromString(id).toString(), me.at("/user/userId").asText());
        assertEquals("catalog.editor", me.at("/user/username").asText());
        assertTrue(me.at("/user/userCode").asText().startsWith("U-"));
        assertFalse(me.toString().contains("password"));
        assertFalse(me.toString().contains("credential"));
        assertEquals(409, call(USERS, account("catalog.editor", "MANAGER"), root).statusCode());
        var other = account("other.user", "MANAGER");
        other.put("email", "CATALOG.EDITOR@example.test");
        assertEquals(409, call(USERS, other, root).statusCode());
        var page = ok(USERS + "?size=1&page=1", null, root);
        assertEquals(1, page.get("content").size());
        assertTrue(page.get("rowCount").asInt() > 1);
        assertTrue(page.at("/pagination/hasPrevious").asBoolean());
        assertEquals(400, call(USERS + "?size=101", null, root).statusCode());
        assertEquals(
            1,
            db.count(
                "SELECT COUNT(*) FROM access_users u JOIN audit_actors a ON u.created_by=a.actor_id WHERE u.id=? AND a.role_name='SUPER_ADMIN'",
                id
            )
        );
        int count = db.count("SELECT COUNT(*) FROM access_users");
        for (String col : List.of("email", "username", "id", "user_code"))
            assertEquals(count, db.count("SELECT COUNT(DISTINCT " + col + ") FROM access_users"));
        context.getBean(MarketSeed.class).run(null);
        assertEquals(count, db.count("SELECT COUNT(*) FROM access_users"));
        assertEquals(me, ok("/v1/auth/me", null, login("Catalog.Editor", password)).get("content"));
    }

    @Test
    void onlyAssignedFeaturesAppearInBothApiVersionsIncludingAggregatesAndExports() throws Exception {
        String root = root(),
            id = create(root, account("stocks", "MANAGER", "inventory", "reports")),
            staff = login("stocks", password);
        var ws = ok("/staff/workspace", null, staff);
        assertFalse(ws.get("products").isEmpty());
        assertFalse(ws.at("/vendors/0").has("bio"));
        for (String key : List.of("orders", "customers", "templates", "stats", "health", "integrations", "events"))
            assertFalse(ws.has(key), key);
        assertFalse(ws.path("settings").has("commissionPct"));
        for (String prefix : List.of("", "/v1"))
            for (String path : List.of(
                "/staff/customers",
                "/desk",
                "/staff/orders",
                "/staff/studio/backups",
                "/staff/reports/people"
            ))
                assertEquals(403, call(prefix + path, null, staff).statusCode(), prefix + path);
        assertEquals(403, call("/staff/settings", Map.of(), staff).statusCode());
        assertEquals(2, ok("/staff/reports", null, staff).size());
        var shops = ok("/v1/staff/shop-options?size=1&page=2", null, staff);
        assertEquals(4, shops.path("rowCount").asInt());
        assertEquals(3, shops.at("/content/0").size());
        assertEquals(403, call("/v1/staff/product-options?purpose=poster", null, staff).statusCode());
        assertEquals(200, set(root, id, true, "poster"));
        assertEquals(401, call("/v1/product/all-products", null, staff).statusCode());
        String poster = login("stocks", password);
        assertEquals(403, call("/staff/products", null, poster).statusCode());
        assertFalse(ok("/v1/staff/workspace", null, poster).at("/content/products/0").has("unitCost"));
        var choices = ok("/v1/staff/product-options?purpose=poster&size=1&page=2", null, poster);
        assertEquals(10, choices.get("rowCount").asInt());
        assertFalse(choices.at("/content/0").has("unitCost"));
        assertEquals(403, call("/staff/product-options?purpose=documents", null, poster).statusCode());
        assertEquals(200, set(root, id, false));
        assertEquals(401, call("/staff/workspace", null, poster).statusCode());
        assertEquals(
            401,
            call("/v1/auth/login", Map.of("username", "stocks", "password", password), null).statusCode()
        );
    }

    @Test
    void delegationFollowsRoleHierarchyAndCannotCreateOrGrantHigherAuthority() throws Exception {
        String root = root(),
            superId = create(root, account("supervisor", "SUPER_MANAGEMENT", "access", "inventory"));
        String supervisor = login("supervisor", password),
            mgrId = create(supervisor, account("shiftlead", "MANAGER", "access", "inventory"));
        String manager = login("shiftlead", password);
        assertEquals(403, set(manager, mgrId, true, "access"));
        assertEquals(403, set(manager, superId, true));
        assertEquals(403, call(USERS, account("anotherlead", "MANAGER"), manager).statusCode());
        assertEquals(403, call(USERS, account("accounts", "MANAGER", "reports"), supervisor).statusCode());
        assertEquals(400, call(USERS, account("invalidgrant", "MANAGER", "unknown"), root).statusCode());
        var vendors = ok(USERS + "?q=padma", null, manager).get("content");
        String vendorId = vendors.get(0).get("userId").asText();
        assertEquals(200, set(manager, vendorId, true, "inventory"));
        assertEquals(400, set(root, vendorId, true, "team"));
        assertEquals(403, set(manager, vendorId, true, "orders"));
        assertEquals(200, set(supervisor, mgrId, true, "inventory"));
        assertEquals(401, call(USERS, null, manager).statusCode());
        assertEquals(403, call(USERS, null, login("shiftlead", password)).statusCode());
        assertEquals(401, call(USERS, null, null).statusCode());
    }

    @Test
    void editingShopMetadataDoesNotConferCredentialOrDelegationPrivileges() throws Exception {
        create(root(), account("shop.editor", "MANAGER", "vendors"));
        String editor = login("shop.editor", password);
        var shop = db.one("SELECT id,name,location,bio,active FROM shops WHERE id='padma'");
        shop.put("location", "Dhaka City");
        assertEquals(200, call("/staff/vendors", shop, editor).statusCode());
        shop.put("password", UUID.randomUUID().toString());
        assertEquals(403, call("/staff/vendors", shop, editor).statusCode());
        assertNull(db.one("SELECT password_hash FROM shops WHERE id='padma'").get("passwordHash"));
    }
}
