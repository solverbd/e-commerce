package com.zeronotzeroit.zcommerce.access.dto;

import com.zeronotzeroit.zcommerce.model.SessionGrant;
import java.time.Instant;

public record LoginResponseDto(String username, String token, String tokenType, Instant expiresAt, String role, String vendorId, String name) {
    public static LoginResponseDto from(String username, SessionGrant g) {
        return new LoginResponseDto(username, g.token(), g.tokenType(), g.expiresAt(), g.role(), g.vendorId(), g.name());
    }
    @Override public String toString() { return "LoginResponseDto[redacted]"; }
}
