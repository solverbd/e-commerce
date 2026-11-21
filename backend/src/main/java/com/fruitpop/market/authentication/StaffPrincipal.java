package com.fruitpop.market.authentication;

import static org.springframework.http.HttpStatus.FORBIDDEN;

import org.springframework.web.server.ResponseStatusException;

/** Server-resolved identity. Never bind this type from a request body or a client header. */
public record StaffPrincipal(StaffRole role, String subject, int actorId, String sessionId) implements java.security.Principal {
    @Override public String getName() { return subject; }

    public boolean admin() { return role == StaffRole.MANAGER; }
    public String vendor() { return role == StaffRole.VENDOR ? subject : ""; }

    public StaffPrincipal workspace() {
        if (role == StaffRole.REPRESENTATIVE) throw new ResponseStatusException(FORBIDDEN, "Support desk access only.");
        return this;
    }

    public void requireManager() {
        if (!admin()) throw new ResponseStatusException(FORBIDDEN, "Store manager access required.");
    }

    public void requireShop(String shop) {
        if (!admin() && !(role == StaffRole.VENDOR && subject.equals(shop))) {
            throw new ResponseStatusException(FORBIDDEN, "This item belongs to another shop.");
        }
    }

    public String desk() {
        if (admin()) return "Manager";
        if (role == StaffRole.REPRESENTATIVE) return subject;
        throw new ResponseStatusException(FORBIDDEN, "Representative access required.");
    }
}
