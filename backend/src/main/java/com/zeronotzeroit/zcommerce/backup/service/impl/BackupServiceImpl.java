package com.zeronotzeroit.zcommerce.backup.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;
import static com.zeronotzeroit.zcommerce.utility.MarketRules.*;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.backup.service.BackupService;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import com.zeronotzeroit.zcommerce.utility.RequestLimiter;
import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class BackupServiceImpl implements BackupService {

    final MarketRepository db;
    private final RequestLimiter limiter;
    private final boolean demo;
    final SnapshotWriter writer;
    final Path dir;
    final String configuredKey;

    BackupServiceImpl(
        MarketRepository d,
        RequestLimiter limiter,
        @Value("${app.demo}") boolean demo,
        SnapshotWriter w,
        @Value("${BACKUP_DIR:./.data/backups}") String path,
        @Value("${BACKUP_KEY:}") String key
    ) {
        db = d;
        this.limiter = limiter;
        this.demo = demo;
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
        require(demo, "Configure BACKUP_KEY in the server secret store first.");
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

    @Override
    public Object list(StaffPrincipal actor) {
        actor.requireManager();
        return Map.of(
            "runs",
            db.rows("SELECT * FROM backup_runs ORDER BY created_at DESC,id DESC LIMIT 100"),
            "policy",
            db.one("SELECT backup_auto,backup_hours,backup_keep FROM market_policy WHERE id=1"),
            "keyConfigured",
            demo || !configuredKey.isEmpty()
        );
    }

    @Override
    public Object plan(Map<String, Object> b, StaffPrincipal actor) throws Exception {
        actor.requireManager();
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

    @Override
    public Object manual(StaffPrincipal actor, String clientAddress) {
        actor.requireManager();
        limiter.limit(clientAddress, "backup", 3);
        return run("Manual");
    }

    @Override
    public Resource download(String id, StaffPrincipal actor) {
        actor.requireManager();
        require(id.matches("[0-9a-f-]{36}"), "Invalid backup ID.");
        db.one("SELECT id FROM backup_runs WHERE id=? AND state_name='Ready'", id);
        var f = new FileSystemResource(dir.resolve(id + ".fpop"));
        require(f.exists(), "Archive missing from backup storage.");
        return f;
    }

    @Scheduled(initialDelay = 60000, fixedDelay = 60000)
    public synchronized void schedule() {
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
