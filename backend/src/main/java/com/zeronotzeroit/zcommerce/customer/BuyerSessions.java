package com.zeronotzeroit.zcommerce.customer;

import com.zeronotzeroit.zcommerce.authentication.Credentials;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Single-instance, revocable shopper sessions. Neither raw bearer tokens nor sessions enter a backup. */
@Component
public class BuyerSessions {

    public record Buyer(String id, String sessionKey) {}

    private record Session(String buyer, Instant expires) {}

    private final Map<String, Session> active = new ConcurrentHashMap<>();
    private final Clock clock;

    public BuyerSessions(Clock clock) {
        this.clock = clock;
    }

    static String digest(String raw) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    Map<String, Object> open(String id) {
        String token = Credentials.token();
        var expires = clock.instant().plus(Duration.ofHours(8));
        active.put(digest(token), new Session(id, expires));
        return Map.of("token", token, "expiresAt", expires);
    }

    public Buyer authenticate(String token) {
        var key = digest(token);
        var session = active.get(key);
        if (session == null || !clock.instant().isBefore(session.expires())) {
            active.remove(key);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to your customer account.");
        }
        return new Buyer(session.buyer(), key);
    }

    void close(Buyer buyer) {
        active.remove(buyer.sessionKey());
    }

    @Scheduled(fixedDelay = 60000)
    void expire() {
        active.values().removeIf(s -> !s.expires().isAfter(clock.instant()));
    }
}
