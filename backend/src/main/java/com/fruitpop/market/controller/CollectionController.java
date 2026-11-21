package com.fruitpop.market.controller;

import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.model.InventoryEdit;
import com.fruitpop.market.model.PageResult;
import com.fruitpop.market.service.CollectionService;
import com.fruitpop.market.utility.URLConstraint;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({URLConstraint.API, URLConstraint.V1})
public class CollectionController {
    private final CollectionService service;
    public CollectionController(CollectionService service) { this.service = service; }

    @GetMapping("/products")
    PageResult<Map<String, Object>> products(@RequestParam Map<String, String> params) {
        return service.products(params);
    }

    @GetMapping("/staff/orders")
    PageResult<Map<String, Object>> orders(
        @AuthenticationPrincipal StaffPrincipal staff, @RequestParam Map<String, String> params
    ) {
        return service.orders(staff, params);
    }

    @GetMapping("/staff/customers")
    PageResult<Map<String, Object>> customers(
        @AuthenticationPrincipal StaffPrincipal staff, @RequestParam Map<String, String> params
    ) {
        return service.customers(staff, params);
    }

    @GetMapping("/staff/products")
    PageResult<Map<String, Object>> inventory(
        @AuthenticationPrincipal StaffPrincipal staff, @RequestParam Map<String, String> params
    ) {
        return service.inventory(staff, params);
    }

    @GetMapping("/staff/vendors")
    PageResult<Map<String, Object>> shops(
        @AuthenticationPrincipal StaffPrincipal staff, @RequestParam Map<String, String> params
    ) {
        return service.shops(staff, params);
    }

    @GetMapping("/staff/inventory-audits")
    PageResult<InventoryEdit> inventoryAudits(
        @AuthenticationPrincipal StaffPrincipal staff, @RequestParam Map<String, String> params
    ) {
        return service.inventoryAudits(staff, params);
    }
}
