package com.zeronotzeroit.zcommerce.catalog.controller;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.catalog.dto.ProductDto;
import com.zeronotzeroit.zcommerce.catalog.dto.ProductResponse;
import com.zeronotzeroit.zcommerce.catalog.service.InventoryService;
import com.zeronotzeroit.zcommerce.collections.service.CollectionService;
import com.zeronotzeroit.zcommerce.model.PageResult;
import com.zeronotzeroit.zcommerce.utility.URLConstraint.Product;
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
    ProductResponse.Id create(@Valid @RequestBody ProductDto product, @AuthenticationPrincipal StaffPrincipal staff) {
        return new ProductResponse.Id(inventory.saveProduct(null, product.fields(), staff));
    }
    @PutMapping(Product.UPDATE)
    ProductResponse.Id update(@PathVariable @Pattern(regexp = PRODUCT_ID) String id,
            @Valid @RequestBody ProductDto product, @AuthenticationPrincipal StaffPrincipal staff) {
        return new ProductResponse.Id(inventory.saveProduct(id, product.fields(), staff));
    }
    @DeleteMapping(Product.DELETE)
    ProductResponse.Id archive(@PathVariable @Pattern(regexp = PRODUCT_ID) String id, @AuthenticationPrincipal StaffPrincipal staff) {
        inventory.archive(id, staff);
        return new ProductResponse.Id(id);
    }
    @GetMapping(Product.DETAILS)
    ProductResponse details(@PathVariable @Pattern(regexp = PRODUCT_ID) String id, @AuthenticationPrincipal StaffPrincipal staff) {
        return ProductResponse.from(inventory.details(id, staff));
    }
    @GetMapping(Product.ALL)
    PageResult<ProductResponse> all(@RequestParam Map<String, String> query, @AuthenticationPrincipal StaffPrincipal staff) {
        return lists.inventory(staff, query).map(ProductResponse::from);
    }
}
