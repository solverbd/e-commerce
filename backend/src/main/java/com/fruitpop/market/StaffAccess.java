package com.fruitpop.market;

import static com.fruitpop.market.Data.*;
import static org.springframework.http.HttpStatus.*;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
class StaffAccess {

    record Staff(String vendor, long expires) {
        boolean admin() {
            return vendor.isEmpty();
        }
    }

    record Window(long since, int n) {}

    final Map<String, Staff> sessions = new ConcurrentHashMap<>();
    final Map<String, Window> windows = new ConcurrentHashMap<>();
    final Data db;
    final boolean demo;
    final String password;

    StaffAccess(
        Data db,
        @Value("${app.demo}") boolean demo,
        @Value("${app.admin-password}") String password
    ) {
        this.db = db;
        this.demo = demo;
        this.password = password;
        if (!demo && password.length() < 12) throw new IllegalStateException(
            "Set ADMIN_PASSWORD to a strong password of at least 12 characters for a non-demo deployment."
        );
    }

    static String token() {
        byte[] bytes = new byte[24];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    void limit(HttpServletRequest r, String action, int maximum) {
        long now = System.currentTimeMillis();
        var w = windows.compute(action + ":" + r.getRemoteAddr(), (k, v) ->
            v == null || now - v.since > 60000 ? new Window(now, 1) : new Window(v.since, v.n + 1)
        );
        if (w.n > maximum) throw new ResponseStatusException(
            TOO_MANY_REQUESTS,
            "Too many requests. Please try again in a minute."
        );
    }

    Map<String, Object> login(Map<String, Object> b, HttpServletRequest r) {
        limit(r, "login", 20);
        String vendor = val(b, "vendorId"),
            pw = field(b, "password", 0, 180);
        boolean valid;
        if (vendor.isEmpty()) valid = demo || (!password.isBlank() && same(password, pw));
        else {
            var rows = db.rows("SELECT password_hash FROM shops WHERE id=? AND active=true", vendor);
            valid = !rows.isEmpty() && (demo || verify(pw, val(rows.get(0), "passwordHash")));
        }
        if (!valid) throw new ResponseStatusException(UNAUTHORIZED, "Incorrect workspace credentials.");
        String t = token();
        sessions.put(t, new Staff(vendor, System.currentTimeMillis() + 28800000));
        return Map.of("token", t, "vendorId", vendor, "role", vendor.isEmpty() ? "Manager" : "Vendor");
    }

    static boolean same(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    Staff session(HttpServletRequest r) {
        var s = sessions.get(key(r));
        if (s == null || s.expires < System.currentTimeMillis()) throw new ResponseStatusException(
            UNAUTHORIZED,
            "Sign in to your workspace."
        );
        return s;
    }

    Staff get(HttpServletRequest r) {
        var s = session(r);
        if (s.vendor.startsWith("rep:")) throw new ResponseStatusException(
            FORBIDDEN,
            "Support desk access only."
        );
        if (
            !s.admin() && db.count("SELECT COUNT(*) FROM shops WHERE id=? AND active=true", s.vendor) == 0
        ) throw new ResponseStatusException(FORBIDDEN, "This shop is paused.");
        return s;
    }

    String desk(HttpServletRequest r) {
        var s = session(r);
        if (s.admin()) return "Manager";
        if (
            s.vendor.startsWith("rep:") &&
            db.count(
                "SELECT COUNT(*) FROM employees WHERE id=? AND active=true AND support_agent=true",
                s.vendor.substring(4)
            ) == 1
        ) return s.vendor.substring(4);
        throw new ResponseStatusException(FORBIDDEN, "Representative access required.");
    }

    Map<String, Object> repLogin(Map<String, Object> b, HttpServletRequest r) {
        limit(r, "deskLogin", 12);
        var es = db.rows(
            "SELECT id,name,password_hash FROM employees WHERE email=? AND active=true AND support_agent=true",
            Studio.email(b)
        );
        if (
            es.isEmpty() || !verify(field(b, "password", 1, 180), val(es.get(0), "passwordHash"))
        ) throw new ResponseStatusException(UNAUTHORIZED, "Incorrect desk credentials.");
        String t = token();
        sessions.put(t, new Staff("rep:" + es.get(0).get("id"), System.currentTimeMillis() + 28800000));
        return Map.of("token", t, "name", es.get(0).get("name"));
    }

    String key(HttpServletRequest r) {
        String h = r.getHeader("Authorization");
        return h != null && h.startsWith("Bearer ") ? h.substring(7) : "";
    }

    void owner(HttpServletRequest r) {
        if (!get(r).admin()) throw new ResponseStatusException(FORBIDDEN, "Store manager access required.");
    }

    void scope(Staff s, String vendor) {
        if (!s.admin() && !s.vendor.equals(vendor)) throw new ResponseStatusException(
            FORBIDDEN,
            "This item belongs to another shop."
        );
    }

    void revoke(String vendor) {
        sessions.entrySet().removeIf(e -> e.getValue().vendor.equals(vendor));
    }

    @Scheduled(fixedDelay = 60000)
    void expire() {
        long t = System.currentTimeMillis();
        sessions.entrySet().removeIf(e -> e.getValue().expires < t);
        windows.entrySet().removeIf(e -> t - e.getValue().since > 60000);
    }

    static String hash(String pw) {
        String salt = token();
        return salt + ":" + derive(pw, salt);
    }

    static boolean verify(String pw, String stored) {
        String[] a = stored.split(":");
        return a.length == 2 && same(derive(pw, a[0]), a[1]);
    }

    static String derive(String pw, String salt) {
        try {
            var spec = new PBEKeySpec(pw.toCharArray(), salt.getBytes(StandardCharsets.UTF_8), 180000, 256);
            return Base64.getEncoder().encodeToString(
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded()
            );
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
