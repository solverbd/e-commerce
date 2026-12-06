package com.zeronotzeroit.zcommerce.backup.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.zip.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.*;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class SnapshotWriter {

    // Parent-before-child order also defines the offline restore contract.
    public static final List<String> TABLES = List.of(
        "shops",
        "fruits",
        "site_settings",
        "integrations",
        "customers",
        "market_orders",
        "order_lines",
        "shipments",
        "integration_events",
        "market_visits",
        "market_policy",
        "fruit_rules",
        "sale_terms",
        "gl_accounts",
        "gl_entries",
        "gl_lines",
        "employees",
        "attendance",
        "payroll",
        "trade_docs",
        "trade_lines",
        "fruit_reviews",
        "conversations",
        "chat_messages",
        "subscribers",
        "campaigns",
        "mail_outbox",
        "backup_runs",
        "stationery_templates",
        "doc_appearance",
        "customer_coupons",
        "coupon_redemptions",
        "audit_actors",
        "inventory_edits",
        "access_users",
        "access_grants",
        "buyer_accounts", "buyer_orders", "buyer_threads", "staff_role_policies", "order_notice_contacts", "commerce_deliveries"
    );
    final MarketRepository db;
    final ObjectMapper json;

    final String sourcePath;

    SnapshotWriter(MarketRepository d, ObjectMapper j, @Value("${app.backup-source:}") String sourcePath) {
        this.sourcePath = sourcePath;
        db = d;
        json = j;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public void write(Path target, byte[] key) throws Exception {
        var src = new ClassPathResource("backup/project.zip");
        var local = !sourcePath.isBlank()
            ? Path.of(sourcePath)
            : Files.isDirectory(Path.of("frontend"))
              ? Path.of("backend/target/backup-resources/backup/project.zip")
              : Path.of("target/backup-resources/backup/project.zip");
        require(
            src.exists() || Files.isRegularFile(local),
            "Build the project source bundle before taking a backup (npm run build)."
        );
        byte[] iv = new byte[12];
        new SecureRandom().nextBytes(iv);
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        try (var raw = Files.newOutputStream(target)) {
            raw.write("FPOP2\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            raw.write(iv);
            try (var zip = new ZipOutputStream(new CipherOutputStream(raw, cipher))) {
                zip.putNextEntry(new ZipEntry("project.zip"));
                try (var in = src.exists() ? src.getInputStream() : Files.newInputStream(local)) {
                    in.transferTo(zip);
                }
                zip.closeEntry();
                zip.putNextEntry(new ZipEntry("schema.sql"));
                try (var in = new ClassPathResource("schema.sql").getInputStream()) {
                    in.transferTo(zip);
                }
                zip.closeEntry();
                var counts = new LinkedHashMap<String, Long>();
                for (String table : TABLES) {
                    zip.putNextEntry(new ZipEntry("tables/" + table + ".json"));
                    var gen = json.getFactory().createGenerator(zip);
                    gen.disable(JsonGenerator.Feature.AUTO_CLOSE_TARGET);
                    gen.writeStartArray();
                    long[] count = { 0 };
                    db.scan(
                        "SELECT * FROM " + table,
                        (RowCallbackHandler) rs -> {
                            try {
                                gen.writeStartObject();
                                for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                                    Object v = rs.getObject(i);
                                    if (v instanceof java.sql.Timestamp d) v = d.toInstant().toString();
                                    else if (v instanceof java.time.LocalDateTime d) v = d
                                        .toInstant(ZoneOffset.UTC)
                                        .toString();
                                    else if (v instanceof java.sql.Date d) v = d.toLocalDate().toString();
                                    gen.writeObjectField(
                                        rs.getMetaData().getColumnName(i).toLowerCase(Locale.ROOT),
                                        v
                                    );
                                }
                                gen.writeEndObject();
                                count[0]++;
                            } catch (IOException ex) {
                                throw new UncheckedIOException(ex);
                            }
                        }
                    );
                    gen.writeEndArray();
                    gen.close();
                    zip.closeEntry();
                    counts.put(table, count[0]);
                }
                zip.putNextEntry(new ZipEntry("manifest.json"));
                zip.write(
                    json.writeValueAsBytes(
                        Map.of(
                            "format",
                            2,
                            "createdAt",
                            Instant.now().toString(),
                            "tables",
                            TABLES,
                            "rowCounts",
                            counts,
                            "database",
                            db.engine()
                        )
                    )
                );
                zip.closeEntry();
            }
        }
    }
}
