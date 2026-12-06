package com.zeronotzeroit.zcommerce.integration;

import static org.junit.jupiter.api.Assertions.*;

import com.zeronotzeroit.zcommerce.bootstrap.MarketSeed;
import java.util.*;
import org.junit.jupiter.api.Test;

/** Real login, persisted grants and audit on the same MySQL fixture as checkout. */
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
            Map.of("expectedRevision", db.count("SELECT revision FROM access_users WHERE id=?", id), "active", active, "permissions", List.of(grants)),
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

    @Test
    void staleFormCannotUndoSuspensionAndReactivationChecksEveryRetainedGrant() throws Exception {
        String root = root();
        create(root, account("delegate", "MANAGER", "inventory", "access"));
        String delegate = login("delegate", password);
        String id = ok(USERS + "?q=padma", null, delegate).at("/content/0/userId").asText();
        String path = USERS + "/" + id + "/permissions";
        var opened = ok(USERS + "/" + id, null, root).get("content");
        assertTrue(opened.path("revision").isInt());
        assertEquals(400, http("PUT", path, Map.of("active", true, "permissions", List.of()), root).statusCode());
        assertEquals(200, set(root, id, false, "orders", "inventory"));
        var stale = Map.of("active", true, "permissions", List.of("inventory"), "expectedRevision", opened.get("revision").asInt());
        assertEquals(409, http("PUT", path, stale, root).statusCode());
        var paused = ok(USERS + "/" + id, null, root).get("content");
        assertFalse(paused.at("/user/active").asBoolean());
        assertEquals(opened.get("revision").asInt() + 1, paused.get("revision").asInt());
        // Retain orders while revoking inventory. This isn't a new grant of orders.
        assertEquals(200, set(delegate, id, false, "orders"));
        assertEquals(403, set(delegate, id, true, "orders"));
        assertEquals(403, set(delegate, id, false, "orders", "poster"));
        assertEquals(200, set(root, id, true, "orders"));
        assertEquals(200, set(delegate, id, true, "orders", "inventory"));
        var retained = ok(USERS + "/" + id, null, delegate).get("content");
        assertEquals(2, retained.get("permissions").size());
        assertEquals(200, set(delegate, id, true, "orders", "inventory"));
        assertEquals(retained.get("revision"), ok(USERS + "/" + id, null, delegate).at("/content/revision"));
    }

    private static final String TEAM = "/v1/staff/studio/team";

    private static Map<String, Object> employee(String email) {
        return new HashMap<>(Map.of("name", "Test Employee", "email", email,
            "designation", "Assistant", "department", "Service", "joinedOn", "2024-01-01", "salary", 12000,
            "active", true, "supportAgent", false));
    }

    @Test
    void hrCanEditMetadataButCannotPreinstallOrChangeDeskCredentials() throws Exception {
        String root = root();
        create(root, account("hr.editor", "MANAGER", "team"));
        create(root, account("hr.delegate", "MANAGER", "team", "access"));
        String hr = login("hr.editor", password);
        var person = employee("hr@example.test");
        String employee = ok(TEAM, person, hr).at("/content/id").asText();
        person.put("id", employee);
        person.put("password", password);
        assertEquals(403, call(TEAM, person, hr).statusCode());
        assertEquals(400, call(TEAM, person, root).statusCode());
        assertNull(db.one("SELECT password_hash FROM employees WHERE id=?", employee).get("passwordHash"));
        person.put("supportAgent", true);
        ok(TEAM, person, root);
        person.remove("password");
        person.put("designation", "Senior Assistant");
        ok(TEAM, person, hr);
        String id = ok(USERS + "?q=hr@example.test", null, root).at("/content/0/userId").asText();
        assertEquals(200, set(root, id, true)); // even when the representative currently has no grants
        person.put("password", UUID.randomUUID().toString());
        assertEquals(403, call(TEAM, person, login("hr.delegate", password)).statusCode());
    }

    @Test
    void retiringARepresentativeReleasesEmailWithoutReplacingIdentityOrReactivatingPolicy() throws Exception {
        String root = root(), address = "support@example.test";
        var person = employee(address);
        person.put("supportAgent", true);
        person.put("password", password);
        String employee = ok(TEAM, person, root).at("/content/id").asText();
        person.put("id", employee);
        String id = ok(USERS + "?q=" + address, null, root).at("/content/0/userId").asText();
        var session = ok("/desk/login", Map.of("email", address, "password", password), null).path("token").asText();
        person.remove("password");
        person.put("supportAgent", false);
        ok(TEAM, person, root);
        person.put("email", "office@example.test");
        ok(TEAM, person, root);
        assertEquals(401, call("/desk", null, session).statusCode());
        assertNull(db.one("SELECT password_hash FROM employees WHERE id=?", employee).get("passwordHash"));
        assertTrue(ok(USERS + "/" + id, null, root).at("/content/user/email").asText().endsWith("@accounts.invalid"));
        var replacement = employee(address);
        replacement.put("supportAgent", true);
        replacement.put("password", UUID.randomUUID().toString());
        ok(TEAM, replacement, root);
        assertEquals(200, set(root, id, false));
        person.put("supportAgent", true);
        // Even a legacy dormant hash must never become the credential on promotion.
        db.write("UPDATE employees SET password_hash=? WHERE id=?", com.zeronotzeroit.zcommerce.authentication.Credentials.hash(password), employee);
        assertEquals(400, call(TEAM, person, root).statusCode());
        person.put("password", UUID.randomUUID().toString());
        ok(TEAM, person, root);
        var restored = ok(USERS + "/" + id, null, root).get("content");
        assertEquals("office@example.test", restored.at("/user/email").asText());
        assertFalse(restored.at("/user/active").asBoolean());
        assertTrue(restored.get("permissions").isEmpty());
    }

    @Test
    void startupRepairsFormerDeskEmailAndCredentialIdempotently() throws Exception {
        String root = root();
        var person = employee("old@example.test");
        person.put("supportAgent", true);
        person.put("password", password);
        String employee = ok(TEAM, person, root).at("/content/id").asText();
        String id = ok(USERS + "?q=old@example.test", null, root).at("/content/0/userId").asText();
        assertEquals(200, set(root, id, false));
        var old = ok(USERS + "/" + id, null, root).get("content");
        // Rows written by the earlier version, before the directory was updated on demotion.
        db.write("UPDATE employees SET support_agent=false,email='new@example.test' WHERE id=?", employee);
        var seed = context.getBean(MarketSeed.class);
        seed.run(null);
        var fixed = ok(USERS + "/" + id, null, root).get("content");
        assertTrue(fixed.at("/user/email").asText().endsWith("@accounts.invalid"));
        assertNull(db.one("SELECT password_hash FROM employees WHERE id=?", employee).get("passwordHash"));
        assertEquals(old.get("revision"), fixed.get("revision"));
        assertEquals(old.at("/user/userCode"), fixed.at("/user/userCode"));
        assertEquals(old.get("permissions"), fixed.get("permissions"));
        seed.run(null);
        assertEquals(fixed, ok(USERS + "/" + id, null, root).get("content"));
    }

    @Test
    void rootCanRestrictAnOccupationAndReassignNamedStaffWithoutMintingExtraRights() throws Exception {
        String root = root(),
            id = create(root, account("bookkeeper", "ACCOUNTANT", "books", "reports"));
        String old = login("bookkeeper", password);
        var roles = "/v1/access/roles";
        var policy = Map.of("expectedRevision", 0, "permissions", List.of("reports"));
        assertEquals(403, call(roles, null, admin).statusCode());
        assertEquals(403, http("PUT", roles + "/ACCOUNTANT", policy, admin).statusCode());
        assertEquals(400, http("PUT", roles + "/SUPER_ADMIN", policy, root).statusCode());
        assertEquals(
            400,
            http(
                "PUT",
                roles + "/ACCOUNTANT",
                Map.of("expectedRevision", 0, "permissions", List.of("access")),
                root
            ).statusCode()
        );
        assertEquals(200, http("PUT", roles + "/ACCOUNTANT", policy, root).statusCode());
        assertEquals(409, http("PUT", roles + "/ACCOUNTANT", policy, root).statusCode());
        assertEquals(401, call("/v1/auth/me", null, old).statusCode());
        var reduced = login("bookkeeper", password);
        assertEquals(403, call("/staff/studio/books", null, reduced).statusCode());
        assertEquals(0, ok("/staff/reports", null, reduced).size());
        var job = Map.of("expectedRevision", 0, "role", "DIGITAL_MARKETER");
        assertEquals(403, http("PUT", USERS + "/" + id + "/role", job, admin).statusCode());
        assertEquals(200, http("PUT", USERS + "/" + id + "/role", job, root).statusCode());
        assertEquals(401, call("/v1/auth/me", null, reduced).statusCode());
        var marketer = login("bookkeeper", password);
        assertEquals("DIGITAL_MARKETER", ok("/v1/auth/me", null, marketer).at("/content/user/role").asText());
        assertEquals(403, call("/staff/studio/news", null, marketer).statusCode());
        assertEquals(200, set(root, id, true, "news", "poster"));
        assertEquals(200, call("/staff/studio/news", null, login("bookkeeper", password)).statusCode());
    }

}
