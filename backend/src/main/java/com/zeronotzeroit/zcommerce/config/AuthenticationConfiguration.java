package com.zeronotzeroit.zcommerce.config;

import com.auth0.jwt.algorithms.Algorithm;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class AuthenticationConfiguration {
    @Bean
    Clock applicationClock() { return Clock.systemUTC(); }

    @Bean
    Algorithm staffJwtAlgorithm(@Value("${app.auth.jwt-secret:}") String configured) {
        byte[] key;
        if (configured.isEmpty()) {
            // A single app instance already expires every session on restart. Never use a shared default secret.
            key = new byte[32];
            new SecureRandom().nextBytes(key);
        } else {
            try {
                key = Base64.getDecoder().decode(configured);
            } catch (IllegalArgumentException ex) {
                throw new IllegalStateException("JWT_SECRET must be a Base64-encoded key.");
            }
            if (key.length < 32) throw new IllegalStateException("JWT_SECRET needs at least 32 random bytes.");
        }
        return Algorithm.HMAC256(key);
    }
}
