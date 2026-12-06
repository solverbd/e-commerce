package com.zeronotzeroit.zcommerce.model;

import java.time.Instant;

/** Wire contract shared by staff and desk login. The bearer value must never appear in logs. */
public record SessionGrant(String token, String tokenType, Instant expiresAt, String role, String vendorId, String name) {
    @Override public String toString() { return "SessionGrant[role=" + role + ", expiresAt=" + expiresAt + "]"; }
}
