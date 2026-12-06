package com.zeronotzeroit.zcommerce.access.controller;

import com.zeronotzeroit.zcommerce.access.service.RolePolicies;
import com.zeronotzeroit.zcommerce.authentication.*;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Set;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(URLConstraint.V1 + "/access/roles")
class RolePolicyController {

    record Edit(
        @NotNull @Size(max = 32) Set<@NotBlank @Size(max = 32) String> permissions,
        @NotNull @PositiveOrZero Integer expectedRevision
    ) {}

    private final RolePolicies policies;

    RolePolicyController(RolePolicies policies) {
        this.policies = policies;
    }

    @GetMapping
    Object roles(@AuthenticationPrincipal StaffPrincipal actor) {
        return policies.list(actor);
    }

    @PutMapping("/{role}")
    Object edit(
        @AuthenticationPrincipal StaffPrincipal actor,
        @PathVariable StaffRole role,
        @Valid @RequestBody Edit b
    ) {
        return policies.set(actor, role, b.permissions(), b.expectedRevision());
    }
}
