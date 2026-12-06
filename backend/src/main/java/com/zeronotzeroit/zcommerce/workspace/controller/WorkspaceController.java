package com.zeronotzeroit.zcommerce.workspace.controller;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import com.zeronotzeroit.zcommerce.workspace.service.WorkspaceService;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({URLConstraint.API + URLConstraint.STAFF, URLConstraint.V1 + URLConstraint.STAFF})
public class WorkspaceController {
    private final WorkspaceService service;

    public WorkspaceController(WorkspaceService service) {
        this.service = service;
    }

    @GetMapping("/customers/{mobile}/coupons")
    Object coupons(
        @PathVariable String mobile,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.coupons(mobile, actor);
    }

    @PostMapping("/customers/{mobile}/coupons")
    Object issue(
        @PathVariable String mobile,
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.issue(mobile, b, actor);
    }

    @PostMapping("/coupons/{id}/state")
    Object toggleCoupon(
        @PathVariable String id,
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.toggleCoupon(id, b, actor);
    }

    @GetMapping("/workspace")
    Map<String, Object> workspace(
        @AuthenticationPrincipal StaffPrincipal actor,
        @RequestParam Map<String, String> params
    ) {
        return service.workspace(actor, params);
    }

    @PostMapping("/vendors")
    Map<String, String> saveVendor(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.saveVendor(b, actor);
    }

    @PostMapping("/customers")
    Map<String, Boolean> customer(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.customer(b, actor);
    }

    @PostMapping("/orders/{id}/status")
    Map<String, Boolean> change(
        @PathVariable("id") String id,
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.change(id, b, actor);
    }

    @PostMapping("/orders/{id}/pack")
    Map<String, Boolean> pack(
        @PathVariable("id") String id,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.pack(id, actor);
    }

    @PostMapping("/orders/{id}/dispatch")
    Map<String, Object> dispatch(
        @PathVariable("id") String id,
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.dispatch(id, b, actor);
    }

    @PostMapping("/orders/{id}/reconcile")
    Map<String, Boolean> reconcile(
        @PathVariable("id") String id,
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.reconcile(id, b, actor);
    }

    @PostMapping("/settings")
    Map<String, Boolean> settings(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.settings(b, actor);
    }

    @PostMapping("/integrations/{code}")
    Map<String, Boolean> connection(
        @PathVariable("code") String code,
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.connection(code, b, actor);
    }

    @PostMapping("/integrations/{code}/check")
    Map<String, String> check(
        @PathVariable("code") String code,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.check(code, actor);
    }

    @PostMapping("/events/{id}/retry")
    Map<String, Boolean> retry(
        @PathVariable("id") String id,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.retry(id, actor);
    }
}
