package com.zeronotzeroit.zcommerce.testing;

import com.zeronotzeroit.zcommerce.backup.service.impl.SnapshotWriter;
import java.sql.*;
import java.util.*;

/** Test classpath only. Never reads the application's DB_URL, DB_USER or DB_PASSWORD. */
public final class MysqlFixture {

    public static final String USER = "zcommerce_ci";
    private final String url, key;

    private MysqlFixture(String port, String key) {
        if (
            !port.matches("[0-9]{1,5}") ||
            Integer.parseInt(port) < 1 ||
            Integer.parseInt(port) > 65535 ||
            !key.matches("[a-f0-9]{64}")
        ) {
            throw new IllegalStateException(
                "Missing disposable CI MySQL fixture; refusing to use the store DB."
            );
        }
        this.url =
            "jdbc:mysql://127.0.0.1:" +
            port +
            "/zcommerce?connectionTimeZone=UTC&allowPublicKeyRetrieval=true";
        this.key = key;
    }

    public String url() {
        return url;
    }

    public String password() {
        return key;
    }

    public static MysqlFixture verified() {
        var fixture = new MysqlFixture(
            System.getenv().getOrDefault("ZCOMMERCE_FIXTURE_PORT", ""),
            System.getenv().getOrDefault("ZCOMMERCE_FIXTURE_KEY", "")
        );
        // Before Spring has a chance to run schema.sql or MarketSeed, not just before DELETE.
        try (var db = fixture.connect()) {
            fixture.verifyOwner(db);
        } catch (SQLException e) {
            throw new IllegalStateException("Not the disposable MySQL fixture.", e);
        }
        return fixture;
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url, USER, key);
    }

    private void verifyOwner(Connection db) throws SQLException {
        // Only the owner of the ephemeral CI service installs this per-run marker; neither the app nor
        // these tests create it. A schema name, a flag, or an accidentally forwarded port is not proof.
        try (
            var q = db.prepareStatement(
                """
                SELECT 1 FROM ci_fixture_guard WHERE digest=SHA2(?,256) AND DATABASE()='zcommerce'
                AND SUBSTRING_INDEX(CURRENT_USER(),'@',1)='zcommerce_ci'
                """
            )
        ) {
            q.setString(1, key);
            try (var rs = q.executeQuery()) {
                if (!rs.next()) throw new IllegalStateException("Wrong fixture owner. Nothing was reset.");
            }
        }
    }

    public void reset() throws SQLException {
        try (var db = connect(); var sql = db.createStatement()) {
            db.setAutoCommit(false);
            verifyOwner(db); // same connection as every destructive statement
            var existing = new HashSet<String>();
            try (var rs = sql.executeQuery("SHOW TABLES")) {
                while (rs.next()) existing.add(rs.getString(1));
            }
            var tables = new ArrayList<>(SnapshotWriter.TABLES);
            Collections.reverse(tables);
            for (String table : tables)
                if (existing.contains(table)) sql.executeUpdate("DELETE FROM " + table);
            db.commit();
        }
    }
}
