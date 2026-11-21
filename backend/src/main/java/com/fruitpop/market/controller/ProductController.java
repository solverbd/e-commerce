package com.fruitpop.market.controller;

import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.dto.ProductDto;
import com.fruitpop.market.model.PageResult;
import com.fruitpop.market.service.CollectionService;
import com.fruitpop.market.service.InventoryService;
import com.fruitpop.market.utility.URLConstraint.Product;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(Product.ROOT)
public class ProductController {
    private static final String PRODUCT_ID = "[a-zA-Z0-9_-]{1,42}";
    private final InventoryService inventory;
    private final CollectionService lists;

    public ProductController(InventoryService inventory, CollectionService lists) {
        this.inventory = inventory;
        this.lists = lists;
    }

    @PostMapping(Product.CREATE)
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, String> create(@Valid @RequestBody ProductDto product, @AuthenticationPrincipal StaffPrincipal staff) {
        return Map.of("id", inventory.saveProduct(null, product.fields(), staff));
    }
    @PutMapping(Product.UPDATE)
    Map<String, String> update(@PathVariable @Pattern(regexp = PRODUCT_ID) String id,
            @Valid @RequestBody ProductDto product, @AuthenticationPrincipal StaffPrincipal staff) {
        return Map.of("id", inventory.saveProduct(id, product.fields(), staff));
    }
    @DeleteMapping(Product.DELETE)
    Map<String, String> archive(@PathVariable @Pattern(regexp = PRODUCT_ID) String id, @AuthenticationPrincipal StaffPrincipal staff) {
        inventory.archive(id, staff);
        return Map.of("id", id);
    }
    @GetMapping(Product.DETAILS)
    Map<String, Object> details(@PathVariable @Pattern(regexp = PRODUCT_ID) String id, @AuthenticationPrincipal StaffPrincipal staff) {
        return inventory.details(id, staff);
    }
    @GetMapping(Product.ALL)
    PageResult<Map<String, Object>> all(@RequestParam Map<String, String> query, @AuthenticationPrincipal StaffPrincipal staff) {
        return lists.inventory(staff, query);
    }
}
