package com.fruitpop.market.controller;

import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.service.InventoryService;
import com.fruitpop.market.service.WorkspaceService;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staff")
public class WorkspaceController {
    private final WorkspaceService service;

    private final InventoryService inventory;

    public WorkspaceController(WorkspaceService service, InventoryService inventory) {
        this.inventory = inventory;
        this.service = service;
    }

    @GetMapping("/customers/{mobile}/coupons")
    Object coupons(
        @PathVariable String mobile,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.coupons(mobile, actor);
    }

    @PostMapping("/customers/{mobile}/coupons")
    Object issue(
        @PathVariable String mobile,
        @RequestBody Map<String, Object> b,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.issue(mobile, b, actor);
    }

    @PostMapping("/coupons/{id}/state")
    Object toggleCoupon(
        @PathVariable String id,
        @RequestBody Map<String, Object> b,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.toggleCoupon(id, b, actor);
    }

    @GetMapping("/workspace")
    Map<String, Object> workspace(
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor,
        @RequestParam Map<String, String> params
    ) {
        return service.workspace(actor, params);
    }

    @PostMapping("/products")
    Map<String, String> saveProduct(
        @RequestBody Map<String, Object> b,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return Map.of("id", inventory.saveProduct(b, actor));
    }

    @PostMapping("/vendors")
    Map<String, String> saveVendor(
        @RequestBody Map<String, Object> b,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.saveVendor(b, actor);
    }

    @PostMapping("/customers")
    Map<String, Boolean> customer(
        @RequestBody Map<String, Object> b,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.customer(b, actor);
    }

    @PostMapping("/orders/{id}/status")
    Map<String, Boolean> change(
        @PathVariable("id") String id,
        @RequestBody Map<String, Object> b,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.change(id, b, actor);
    }

    @PostMapping("/orders/{id}/pack")
    Map<String, Boolean> pack(
        @PathVariable("id") String id,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.pack(id, actor);
    }

    @PostMapping("/orders/{id}/dispatch")
    Map<String, Object> dispatch(
        @PathVariable("id") String id,
        @RequestBody Map<String, Object> b,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.dispatch(id, b, actor);
    }

    @PostMapping("/orders/{id}/reconcile")
    Map<String, Boolean> reconcile(
        @PathVariable("id") String id,
        @RequestBody Map<String, Object> b,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.reconcile(id, b, actor);
    }

    @PostMapping("/settings")
    Map<String, Boolean> settings(
        @RequestBody Map<String, Object> b,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.settings(b, actor);
    }

    @PostMapping("/integrations/{code}")
    Map<String, Boolean> connection(
        @PathVariable("code") String code,
        @RequestBody Map<String, Object> b,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.connection(code, b, actor);
    }

    @PostMapping("/integrations/{code}/check")
    Map<String, String> check(
        @PathVariable("code") String code,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.check(code, actor);
    }

    @PostMapping("/events/{id}/retry")
    Map<String, Boolean> retry(
        @PathVariable("id") String id,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.retry(id, actor);
    }
}
