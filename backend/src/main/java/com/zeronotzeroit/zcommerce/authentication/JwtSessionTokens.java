package com.zeronotzeroit.zcommerce.authentication;

import static org.springframework.http.HttpStatus.UNAUTHORIZED;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
final class JwtSessionTokens {
    private static final String ISSUER = "zcommerce";
    private static final String AUDIENCE = "zcommerce-staff";
    private final Algorithm algorithm;
    private final JWTVerifier verifier;

    JwtSessionTokens(Algorithm algorithm, Clock clock) {
        this.algorithm = algorithm;
        // Pin the algorithm; never choose a verification key or algorithm from untrusted headers.
        var policy = (JWTVerifier.BaseVerification) JWT.require(algorithm).withIssuer(ISSUER).withAudience(AUDIENCE)
            .withClaimPresence("exp").withClaimPresence("iat").withClaimPresence("sub")
            .withClaimPresence("jti").withClaimPresence("role");
        verifier = policy.build(clock);
    }

    String issue(StaffPrincipal principal, Instant issued, Instant expires) {
        return JWT.create().withIssuer(ISSUER).withAudience(AUDIENCE).withSubject(principal.subject())
            .withJWTId(principal.sessionId()).withClaim("role", principal.role().name())
            .withIssuedAt(issued).withExpiresAt(expires).sign(algorithm);
    }

    DecodedJWT verify(String token) {
        if (token == null || token.isBlank() || token.length() > 4096) throw unauthorized();
        try {
            var claims = verifier.verify(token);
            if (claims.getId() == null || claims.getSubject() == null || claims.getExpiresAtAsInstant() == null ||
                claims.getIssuedAtAsInstant() == null || claims.getClaim("role").asString() == null) throw unauthorized();
            return claims;
        } catch (JWTVerificationException | IllegalArgumentException ex) {
            throw unauthorized();
        }
    }

    static ResponseStatusException unauthorized() {
        return new ResponseStatusException(UNAUTHORIZED, "Sign in to your workspace.");
    }
}
