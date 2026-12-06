package com.zeronotzeroit.zcommerce.testing;

import com.zeronotzeroit.zcommerce.ZCommerceApplication;
import com.zeronotzeroit.zcommerce.authentication.Credentials;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import java.nio.file.*;
import java.util.Objects;
import org.springframework.boot.builder.SpringApplicationBuilder;

/** Playwright owns this server; never connect the mutating journeys to a running operator instance. */
public final class BrowserFixture {

    public static void main(String[] args) throws Exception {
        var mysql = MysqlFixture.verified();
        var password = Objects.requireNonNull(System.getenv("ZCOMMERCE_BROWSER_PASSWORD"));
        var rootPassword = Objects.requireNonNull(System.getenv("ZCOMMERCE_BROWSER_ROOT_PASSWORD"));
        var dist = Path.of(Objects.requireNonNull(System.getenv("ZCOMMERCE_UI_DIST")));
        var admin = Path.of(Objects.requireNonNull(System.getenv("ZCOMMERCE_ADMIN_DIST")));
        if (!Files.isRegularFile(dist.resolve("index.html")) || !Files.isRegularFile(admin.resolve("index.html"))) throw new IllegalStateException(
            "Build both web apps first."
        );
        var scratch = Files.createTempDirectory("zcommerce-browser-");
        var ready = Files.createDirectory(scratch.resolve("www"));
        mysql.reset();
        var context = new SpringApplicationBuilder(ZCommerceApplication.class).run(
            "--spring.datasource.url=" + mysql.url(),
            "--spring.datasource.username=" + MysqlFixture.USER,
            "--spring.datasource.password=" + mysql.password(),
            "--app.admin-password=" + password,
            "--SUPER_ADMIN_EMAIL=browser-root@example.test",
            "--SUPER_ADMIN_PASSWORD=" + rootPassword,
            "--app.demo=true",
            "--app.live=false",
            "--ENABLE_LIVE_MAIL=false",
            "--ENABLE_COMMERCE_MAIL=false",
            "--BACKUP_DIR=" + scratch.resolve("backups"),
            "--BACKUP_KEY=",
            "--server.address=127.0.0.1",
            "--server.port=18081",
            "--app.admin-ui=" + admin.toUri(),
            "--spring.web.resources.static-locations=" + ready.toUri() + "," + dist.toUri()
        );
        context
            .getBean(MarketRepository.class)
            .write("UPDATE shops SET password_hash=?", Credentials.hash(password));
        Files.writeString(ready.resolve("fixture-ready.txt"), "ready");
    }
}
