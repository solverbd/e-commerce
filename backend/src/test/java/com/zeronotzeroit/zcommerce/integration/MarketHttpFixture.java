package com.zeronotzeroit.zcommerce.integration;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.*;
import com.zeronotzeroit.zcommerce.ZCommerceApplication;
import com.zeronotzeroit.zcommerce.testing.MysqlFixture;
import com.zeronotzeroit.zcommerce.bootstrap.MarketSeed;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import com.zeronotzeroit.zcommerce.testing.FixtureTime;
import com.zeronotzeroit.zcommerce.studio.service.impl.Studio;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;

/** The suite must never reset an operator's live or recovery database. */
@Tag("mysql-fixture")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class MarketHttpFixture {
    ServletWebServerApplicationContext context;
    MarketRepository db;
    MysqlFixture mysql;
    final String shopPassword = UUID.randomUUID().toString();
    String base, admin;
    final String managerPassword = UUID.randomUUID().toString();
    final String rootPassword = UUID.randomUUID().toString();
    boolean directoryFixture() { return false; }
    boolean demoFixture() { return true; }
    ObjectMapper json;
    final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @org.junit.jupiter.api.io.TempDir
    static java.nio.file.Path backupDir;

    @BeforeAll
    void start() throws Exception {
        mysql = MysqlFixture.verified();
        // A Java-only checkout can exercise encryption without Node. When packaged, the real project resource takes precedence.
        var sample = backupDir.resolve("source.zip");
        try (var z = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(sample))) {
            z.putNextEntry(new java.util.zip.ZipEntry("backend/src/main/resources/schema.sql"));
            try (var in = getClass().getResourceAsStream("/schema.sql")) {
                in.transferTo(z);
            }
            z.closeEntry();
        }
        context = (ServletWebServerApplicationContext) new SpringApplicationBuilder(
            ZCommerceApplication.class, FixtureTime.class
        ).run(
            "--app.demo=" + demoFixture(),
            "--app.admin-password=" + managerPassword,
            "--SUPER_ADMIN_EMAIL=" + (directoryFixture() ? "root@example.test" : ""),
            "--SUPER_ADMIN_PASSWORD=" + (directoryFixture() ? rootPassword : ""),
            "--app.live=false", "--ENABLE_LIVE_MAIL=false", "--ENABLE_COMMERCE_MAIL=false",
            "--NEWSLETTER_TEST_RECIPIENT=", "--COMMERCE_OPERATIONS_EMAIL=ops@example.test",
            "--server.port=0",
            "--server.address=127.0.0.1",
            "--spring.datasource.url=" + mysql.url(),
            "--spring.datasource.username=" + MysqlFixture.USER,
            "--spring.datasource.password=" + mysql.password(),
            "--app.backup-source=" + sample,
            "--BACKUP_DIR=" + backupDir,
            "--BACKUP_KEY=" + (demoFixture() ? "" : Base64.getEncoder().encodeToString(new java.security.SecureRandom().generateSeed(32))),
            "--spring.main.banner-mode=off",
            "--logging.level.root=WARN"
        );
        base = "http://127.0.0.1:" + context.getWebServer().getPort() + "/api";
        db = context.getBean(MarketRepository.class);
        json = context.getBean(ObjectMapper.class);
    }

    @BeforeEach
    void reset() throws Exception {
        mysql.reset();
        context.getBean(MarketSeed.class).run(null);
        if (demoFixture()) db.write("UPDATE shops SET password_hash=?", com.zeronotzeroit.zcommerce.authentication.Credentials.hash(shopPassword));
        context.getBean(FixtureTime.class).advance(Duration.ofHours(9));
        admin = ok("/staff/login", Map.of("password", managerPassword), null).path("token").asText();
    }

    @AfterAll
    void stop() {
        if (context != null) context.close();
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

    JsonNode order(String method) throws Exception {
        return ok("/orders", basket(method, List.of(item("mango", 2), item("strawberry", 1))), null);
    }

    Map<String, Object> config() {
        var c = db.settings();
        c.putAll(context.getBean(Studio.class).policy());
        return c;
    }

    HttpResponse<String> call(String path, Object body, String token) throws Exception {
        return http(body == null ? "GET" : "POST", path, body, token);
    }

    HttpResponse<String> http(String method, String path, Object body, String token) throws Exception {
        var b = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(15));
        if (body != null) b.header("Content-Type", "application/json");
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() :
            HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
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
}
