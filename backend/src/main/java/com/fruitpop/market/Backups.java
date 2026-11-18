package com.fruitpop.market;

import static com.fruitpop.market.Data.*;
import static com.fruitpop.market.Studio.*;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.zip.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.bind.annotation.*;

@Service
class SnapshotWriter {

    // Parent-before-child order also defines the offline restore contract.
    static final List<String> TABLES = List.of(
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
        "coupon_redemptions"
    );
    final Data db;
    final ObjectMapper json;

    final String sourcePath;

    SnapshotWriter(Data d, ObjectMapper j, @Value("${app.backup-source:}") String sourcePath) {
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
                    db.sql.query(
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

@RestController
@RequestMapping("/api/staff/studio/backups")
class Backups {

    final Data db;
    final StaffAccess auth;
    final SnapshotWriter writer;
    final Path dir;
    final String configuredKey;

    Backups(
        Data d,
        StaffAccess a,
        SnapshotWriter w,
        @Value("${BACKUP_DIR:./.data/backups}") String path,
        @Value("${BACKUP_KEY:}") String key
    ) {
        db = d;
        auth = a;
        writer = w;
        dir = Path.of(path).toAbsolutePath().normalize();
        configuredKey = key;
    }

    byte[] key() throws IOException {
        if (!configuredKey.isBlank()) {
            try {
                byte[] b = Base64.getDecoder().decode(configuredKey);
                if (b.length == 32) return b;
            } catch (IllegalArgumentException ignored) {}
            throw bad("BACKUP_KEY must be a base64-encoded 32-byte key.");
        }
        require(auth.demo, "Configure BACKUP_KEY in the server secret store first.");
        Path f = dir.resolve("demo.key");
        if (!Files.exists(f)) {
            var key = new byte[32];
            new SecureRandom().nextBytes(key);
            Files.createFile(
                f,
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"))
            );
            Files.writeString(f, Base64.getEncoder().encodeToString(key));
        }
        return Base64.getDecoder().decode(Files.readString(f).strip());
    }

    @GetMapping
    Object list(HttpServletRequest r) {
        auth.owner(r);
        return Map.of(
            "runs",
            db.rows("SELECT * FROM backup_runs ORDER BY created_at DESC,id DESC LIMIT 100"),
            "policy",
            db.one("SELECT backup_auto,backup_hours,backup_keep FROM market_policy WHERE id=1"),
            "keyConfigured",
            auth.demo || !configuredKey.isEmpty()
        );
    }

    @PostMapping("/plan")
    Object plan(@RequestBody Map<String, Object> b, HttpServletRequest r) throws Exception {
        auth.owner(r);
        if (yes(b, "backupAuto")) {
            Files.createDirectories(dir);
            key();
        }
        db.write(
            "UPDATE market_policy SET backup_auto=?,backup_hours=?,backup_keep=? WHERE id=1",
            yes(b, "backupAuto"),
            num(b, "backupHours", 1, 720),
            num(b, "backupKeep", 1, 60)
        );
        return Map.of("ok", true);
    }

    synchronized Map<String, Object> run(String trigger) {
        String id = id();
        Path tmp = dir.resolve(id + ".tmp"),
            file = dir.resolve(id + ".fpop");
        db.write(
            "INSERT INTO backup_runs(id,trigger_kind,state_name,byte_count,sha256,detail) VALUES(?,?,'Running',0,'','')",
            id,
            trigger
        );
        try {
            Files.createDirectories(dir);
            byte[] key = key();
            writer.write(tmp, key);
            var md = MessageDigest.getInstance("SHA-256");
            try (var in = new DigestInputStream(Files.newInputStream(tmp), md)) {
                in.transferTo(OutputStream.nullOutputStream());
            }
            String sha = HexFormat.of().formatHex(md.digest());
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE);
            db.write(
                "UPDATE backup_runs SET state_name='Ready',byte_count=?,sha256=?,detail='Encrypted project + database snapshot' WHERE id=?",
                Files.size(file),
                sha,
                id
            );
            int keep = db.count("SELECT backup_keep FROM market_policy WHERE id=1");
            var successful = db.rows(
                "SELECT id FROM backup_runs WHERE state_name='Ready' ORDER BY CASE WHEN id=? THEN 0 ELSE 1 END,created_at DESC,id DESC",
                id
            );
            for (var old : successful.stream().skip(keep).toList()) {
                String k = val(old, "id");
                Files.deleteIfExists(dir.resolve(k + ".fpop"));
                db.write("UPDATE backup_runs SET state_name='Expired' WHERE id=?", k);
            }
            return db.one("SELECT * FROM backup_runs WHERE id=?", id);
        } catch (Exception e) {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException ignored) {}
            db.write(
                "UPDATE backup_runs SET state_name='Failed',detail='Check backup key, storage, and source bundle.' WHERE id=?",
                id
            );
            throw bad(
                "Snapshot failed. Check the server backup key, writable directory and packaged project bundle."
            );
        }
    }

    @PostMapping
    Object manual(HttpServletRequest r) {
        auth.owner(r);
        auth.limit(r, "backup", 3);
        return run("Manual");
    }

    @GetMapping("/{id}")
    ResponseEntity<Resource> download(@PathVariable String id, HttpServletRequest r) {
        auth.owner(r);
        require(id.matches("[0-9a-f-]{36}"), "Invalid backup ID.");
        db.one("SELECT id FROM backup_runs WHERE id=? AND state_name='Ready'", id);
        var f = new FileSystemResource(dir.resolve(id + ".fpop"));
        require(f.exists(), "Archive missing from backup storage.");
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=fruitpop-" + id + ".fpop")
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .body(f);
    }

    @Scheduled(initialDelay = 60000, fixedDelay = 60000)
    synchronized void schedule() {
        var p = db.one("SELECT backup_auto,backup_hours FROM market_policy WHERE id=1");
        if (!yes(p, "backupAuto")) return;
        var since = java.sql.Timestamp.from(Instant.now().minusSeconds(3600L * (int) p.get("backupHours")));
        if (db.count("SELECT COUNT(*) FROM backup_runs WHERE created_at>=?", since) == 0) try {
            run("Automatic");
        } catch (Exception ignored) {
            /* Failure recorded in history. */
        }
    }
}
