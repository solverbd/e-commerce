package com.fruitpop.market.testing;

import com.fruitpop.market.MarketApplication;
import com.fruitpop.market.authentication.Credentials;
import com.fruitpop.market.repository.MarketRepository;
import java.nio.file.*;
import java.util.Objects;
import org.springframework.boot.builder.SpringApplicationBuilder;

/** Playwright owns this server; never connect the mutating journeys to a running operator instance. */
public final class BrowserFixture {

    public static void main(String[] args) throws Exception {
        var mysql = MysqlFixture.verified();
        var password = Objects.requireNonNull(System.getenv("FRUITPOP_BROWSER_PASSWORD"));
        var dist = Path.of(Objects.requireNonNull(System.getenv("FRUITPOP_UI_DIST")));
        if (!Files.isRegularFile(dist.resolve("index.html"))) throw new IllegalStateException(
            "Build the UI first."
        );
        var scratch = Files.createTempDirectory("fruitpop-browser-");
        var ready = Files.createDirectory(scratch.resolve("www"));
        mysql.reset();
        var context = new SpringApplicationBuilder(MarketApplication.class).run(
            "--spring.datasource.url=" + mysql.url(),
            "--spring.datasource.username=" + MysqlFixture.USER,
            "--spring.datasource.password=" + mysql.password(),
            "--app.admin-password=" + password,
            "--SUPER_ADMIN_EMAIL=",
            "--SUPER_ADMIN_PASSWORD=",
            "--app.demo=true",
            "--app.live=false",
            "--ENABLE_LIVE_MAIL=false",
            "--BACKUP_DIR=" + scratch.resolve("backups"),
            "--BACKUP_KEY=",
            "--server.address=127.0.0.1",
            "--server.port=18081",
            "--spring.web.resources.static-locations=" + ready.toUri() + "," + dist.toUri()
        );
        context
            .getBean(MarketRepository.class)
            .write("UPDATE shops SET password_hash=?", Credentials.hash(password));
        Files.writeString(ready.resolve("fixture-ready.txt"), "ready");
    }
}
