package com.zeronotzeroit.zcommerce.authentication;

import static org.springframework.http.HttpStatus.FORBIDDEN;

import org.springframework.web.server.ResponseStatusException;

/** Server-resolved identity. Never bind this type from a request body or a client header. */
public record StaffPrincipal(StaffRole role, String subject, int actorId, String sessionId, String userId, int revision, java.util.Set<String> permissions) implements java.security.Principal {
    public StaffPrincipal { permissions = java.util.Set.copyOf(permissions); }
    public boolean can(String feature) { return permissions.contains(feature); }
    public void require(String permission) {
        if (!can(permission)) throw new ResponseStatusException(FORBIDDEN, "Permission not assigned.");
    }
    public java.util.Set<StaffRole> managedRoles() {
        require("access");
        return switch (role) {
            case SUPER_ADMIN -> java.util.Set.of(StaffRole.SUPER_MANAGEMENT, StaffRole.MANAGER, StaffRole.VENDOR, StaffRole.REPRESENTATIVE);
            case SUPER_MANAGEMENT -> java.util.Set.of(StaffRole.MANAGER, StaffRole.VENDOR, StaffRole.REPRESENTATIVE);
            case MANAGER -> java.util.Set.of(StaffRole.VENDOR, StaffRole.REPRESENTATIVE);
            default -> throw new ResponseStatusException(FORBIDDEN, "Directory management is not allowed.");
        };
    }
    public void requireManages(StaffRole target) {
        if (!managedRoles().contains(target)) throw new ResponseStatusException(FORBIDDEN, "Outside your management scope.");
    }
    @Override public String getName() { return subject; }

    public boolean admin() { return role == StaffRole.MANAGER || role == StaffRole.SUPER_MANAGEMENT || role == StaffRole.SUPER_ADMIN; }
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
