package com.zeronotzeroit.zcommerce.authentication;

import static com.zeronotzeroit.zcommerce.utility.Inputs.bad;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class Credentials {
    public static final int MAX_PASSWORD_CHARS = 180;
    private static final SecureRandom RANDOM = new SecureRandom();
    private Credentials() {}

    /** Opaque guest capability or password salt; not a staff JWT. */
    public static String token() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static boolean same(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    /** Passwords are opaque, unlike names/addresses. Never strip or normalize their characters. */
    public static String password(Map<String, ?> body, String key) {
        Object value = body.get(key);
        if (value == null) return "";
        if (!(value instanceof String s) || s.length() > MAX_PASSWORD_CHARS) throw bad("Invalid password.");
        return s;
    }

    public static String hash(String password) {
        String salt = token();
        return salt + ":" + derive(password, salt);
    }

    public static boolean verify(String password, String stored) {
        String[] parts = stored.split(":", 2);
        return parts.length == 2 && same(derive(password, parts[0]), parts[1]);
    }

    private static String derive(String password, String salt) {
        var spec = new PBEKeySpec(password.toCharArray(), salt.getBytes(StandardCharsets.UTF_8), 180000, 256);
        try {
            return Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded());
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        } finally {
            spec.clearPassword();
        }
    }
}
