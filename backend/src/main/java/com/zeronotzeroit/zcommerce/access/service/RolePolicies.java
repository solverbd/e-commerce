package com.zeronotzeroit.zcommerce.access.service;

import com.zeronotzeroit.zcommerce.access.model.Features;
import com.zeronotzeroit.zcommerce.authentication.*;
import com.zeronotzeroit.zcommerce.notifications.CommerceEvents;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Effective rights = the role ceiling ∩ its configured policy ∩ the individual's grants. */
@Service
public class RolePolicies {

    public record Policy(StaffRole role, Set<String> ceiling, Set<String> permissions, int revision) {}

    private final MarketRepository db;
    private final CommerceEvents notices;

    public RolePolicies(MarketRepository db, CommerceEvents notices) {
        this.db = db;
        this.notices = notices;
    }

    public Policy get(StaffRole role) {
        var ceiling = Features.ceiling(role);
        var rows = db.rows(
            "SELECT feature_keys,revision FROM staff_role_policies WHERE role_name=?",
            role.name()
        );
        if (role == StaffRole.SUPER_ADMIN || rows.isEmpty()) return new Policy(role, ceiling, ceiling, 0);
        var keys = new HashSet<>(Arrays.asList(rows.get(0).get("featureKeys").toString().split(",")));
        keys.retainAll(ceiling);
        return new Policy(role, ceiling, Set.copyOf(keys), ((Number) rows.get(0).get("revision")).intValue());
    }

    private static void root(StaffPrincipal actor) {
        if (actor.role() != StaffRole.SUPER_ADMIN) throw new ResponseStatusException(
            HttpStatus.FORBIDDEN,
            "Super admin only."
        );
    }

    public List<Policy> list(StaffPrincipal actor) {
        root(actor);
        return Arrays.stream(StaffRole.values())
            .filter(r -> r != StaffRole.SUPER_ADMIN)
            .map(this::get)
            .toList();
    }

    @Transactional
    public Policy set(StaffPrincipal actor, StaffRole role, Set<String> grants, int revision) {
        root(actor);
        if (
            role == StaffRole.SUPER_ADMIN || !Features.ceiling(role).containsAll(grants)
        ) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Outside the editable role ceiling.");
        String keys = String.join(",", new TreeSet<>(grants));
        if (revision == 0) db.write(
            "INSERT INTO staff_role_policies(role_name,feature_keys,revision) VALUES(?,?,1)",
            role.name(),
            keys
        );
        else if (
            db.write(
                "UPDATE staff_role_policies SET feature_keys=?,revision=revision+1 WHERE role_name=? AND revision=?",
                keys,
                role.name(),
                revision
            ) !=
            1
        ) throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Role policy changed. Reload it before saving."
        );
        notices.business("role.permissions.changed", role.name(), role.name() + ":" + (revision + 1));
        return get(role);
    }
}
