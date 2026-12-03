package com.fruitpop.market.catalog.controller;

import static com.fruitpop.market.utility.Inputs.val;

import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.catalog.service.InventoryService;
import com.fruitpop.market.utility.URLConstraint;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Compatibility only. V1 separates POST/create from PUT/update and uses a validated DTO. */
@RestController
@RequestMapping(URLConstraint.API + URLConstraint.STAFF)
class LegacyProductController {
    private final InventoryService inventory;
    LegacyProductController(InventoryService inventory) { this.inventory = inventory; }

    @PostMapping("/products")
    Map<String, String> saveProduct(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        String id = val(b, "id");
        return Map.of("id", inventory.saveProduct(id.isEmpty() ? null : id, b, actor));
    }
}
