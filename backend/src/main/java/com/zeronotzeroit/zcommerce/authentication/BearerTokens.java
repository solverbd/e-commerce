package com.zeronotzeroit.zcommerce.authentication;

import jakarta.servlet.http.HttpServletRequest;

public final class BearerTokens {
    private BearerTokens() {}

    public static String read(HttpServletRequest request) {
        String h = request.getHeader("Authorization");
        return h != null && h.regionMatches(true, 0, "Bearer ", 0, 7) ? h.substring(7) : "";
    }
}
