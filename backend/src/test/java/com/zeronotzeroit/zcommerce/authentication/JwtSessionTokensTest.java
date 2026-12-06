package com.zeronotzeroit.zcommerce.authentication;

import static org.junit.jupiter.api.Assertions.*;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import java.security.SecureRandom;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class JwtSessionTokensTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    private static Algorithm key() {
        var key = new byte[32];
        new SecureRandom().nextBytes(key);
        return Algorithm.HMAC256(key);
    }

    @Test
    void verifierRequiresOurKeyIssuerAudienceAndExpiry() {
        var key = key();
        var tokens = new JwtSessionTokens(key, clock);
        var staff = new StaffPrincipal(StaffRole.MANAGER, "manager", 1, "test-session", "test-only", 0, com.zeronotzeroit.zcommerce.access.model.Features.ceiling(StaffRole.MANAGER));
        String valid = tokens.issue(staff, clock.instant(), clock.instant().plusSeconds(60));
        assertEquals("test-session", tokens.verify(valid).getId());
        assertUnauthorized(() -> new JwtSessionTokens(key(), clock).verify(valid));
        assertUnauthorized(() -> new JwtSessionTokens(key, Clock.offset(clock, Duration.ofSeconds(60))).verify(valid));
        var fixture = JWT.create().withSubject("manager").withJWTId("test-session").withClaim("role", "MANAGER")
            .withIssuedAt(clock.instant()).withAudience("zcommerce-staff").withIssuer("zcommerce");
        assertUnauthorized(() -> tokens.verify(fixture.sign(key))); // No expiration
        fixture.withExpiresAt(clock.instant().plusSeconds(60));
        assertUnauthorized(() -> tokens.verify(fixture.withAudience("other-service").sign(key)));
        assertUnauthorized(() -> tokens.verify(fixture.withAudience("zcommerce-staff").withIssuer("other-store").sign(key)));
    }

    private static void assertUnauthorized(org.junit.jupiter.api.function.Executable call) {
        assertEquals(401, assertThrows(ResponseStatusException.class, call).getStatusCode().value());
    }
}
