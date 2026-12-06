package com.zeronotzeroit.zcommerce.access.controller;

import com.zeronotzeroit.zcommerce.access.dto.UserDtos.*;
import com.zeronotzeroit.zcommerce.access.service.DirectoryService;
import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.model.PageResult;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(URLConstraint.V1)
public class AccessController {

    private final DirectoryService directory;

    public AccessController(DirectoryService directory) {
        this.directory = directory;
    }

    @GetMapping("/auth/me")
    Detail me(@AuthenticationPrincipal StaffPrincipal actor) {
        return directory.me(actor);
    }

    @GetMapping("/access/users")
    PageResult<User> list(@AuthenticationPrincipal StaffPrincipal actor, @RequestParam Map<String, String> query) {
        return directory.list(actor, query);
    }

    @GetMapping("/access/users/{id}")
    Detail detail(@AuthenticationPrincipal StaffPrincipal actor, @PathVariable String id) {
        return directory.detail(actor, id);
    }

    @PostMapping("/access/users")
    @ResponseStatus(HttpStatus.CREATED)
    Detail create(@AuthenticationPrincipal StaffPrincipal actor, @Valid @RequestBody Create input) {
        return directory.create(actor, input);
    }

    @PutMapping("/access/users/{id}/permissions")
    Detail policy(
        @AuthenticationPrincipal StaffPrincipal actor,
        @PathVariable String id,
        @Valid @RequestBody Policy input
    ) {
        return directory.policy(actor, id, input);
    }

    @PutMapping("/access/users/{id}/role")
    Detail reassign(@AuthenticationPrincipal StaffPrincipal actor, @PathVariable String id, @Valid @RequestBody RoleChange b) {
        return directory.reassign(actor,id,b);
    }

    @PutMapping("/access/users/{id}/email")
    Detail email(
        @AuthenticationPrincipal StaffPrincipal actor,
        @PathVariable String id,
        @Valid @RequestBody EmailChange input
    ) {
        return directory.email(actor, id, input);
    }
}
