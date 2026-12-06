package com.zeronotzeroit.zcommerce.catalog.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;
import static com.zeronotzeroit.zcommerce.utility.MarketRules.amount;
import static com.zeronotzeroit.zcommerce.utility.MarketRules.grams;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.catalog.model.InventoryEdit;
import com.zeronotzeroit.zcommerce.catalog.model.ProductDetails;
import com.zeronotzeroit.zcommerce.catalog.model.ProductRules;
import com.zeronotzeroit.zcommerce.catalog.repository.CatalogRepository;
import com.zeronotzeroit.zcommerce.catalog.repository.InventoryEditRepository;
import com.zeronotzeroit.zcommerce.catalog.repository.InventoryRepository;
import com.zeronotzeroit.zcommerce.catalog.service.InventoryService;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class InventoryServiceImpl implements InventoryService {
    private final InventoryRepository inventory;
    private final InventoryEditRepository edits;
    private final CatalogRepository catalog;

    InventoryServiceImpl(InventoryRepository inventory, InventoryEditRepository edits, CatalogRepository catalog) {
        this.catalog = catalog;
        this.inventory = inventory;
        this.edits = edits;
    }

    /** The product lock serializes editors with checkout; JDBC changes and JPA audit share one transaction. */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String saveProduct(String id, Map<String, Object> fields, StaffPrincipal staff) {
        String vendor = field(fields, "vendorId", 1, 42);
        staff.workspace().requireShop(vendor);
        if (!staff.admin()) inventory.lockVendorMode();
        boolean create = id == null;
        if (create) id = UUID.randomUUID().toString();
        else {
            var current = inventory.lock(id);
            staff.requireShop(current.vendorId()); // Also check the *stored* owner when transferring a product.
            if (fields.containsKey("previousStock")) require(num(fields, "previousStock", 0, 1000000) == current.stock(),
                "Stock has changed. Refresh and review the current quantity.");
        }
        inventory.requireShop(vendor);
        var details = details(vendor, fields);
        var previous = create ? ProductRules.DEFAULTS : inventory.rules(id);
        var cost = amount(fields.getOrDefault("unitCost", previous.unitCost()));
        require(cost.compareTo(new BigDecimal("9999999999.99")) <= 0, "Unit cost exceeds limit.");
        var rules = new ProductRules(
            staff.admin() && fields.containsKey("featured") ? yes(fields, "featured") : previous.featured(),
            fields.containsKey("warnAt") ? num(fields, "warnAt", 0, 1000000) : previous.warnAt(), cost);

        if (create) inventory.insert(id, details);
        else inventory.update(id, details);
        inventory.saveRules(id, rules);
        recordEdit(id);
        return id;
    }

    @Override
    public Map<String, Object> details(String id, StaffPrincipal staff) {
        staff.workspace();
        return catalog.inventoryItem(id, staff.admin() ? null : staff.subject());
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void archive(String id, StaffPrincipal staff) {
        staff.workspace();
        if (!staff.admin()) inventory.lockVendorMode();
        var current = inventory.lock(id);
        staff.requireShop(current.vendorId());
        if (current.listed()) {
            inventory.archive(id);
            recordEdit(id);
        }
    }

    private void recordEdit(String id) {
        var edit = edits.findByProductId(id).orElseGet(() -> new InventoryEdit(id));
        edit.recordEdit();
        edits.save(edit);
    }

    private ProductDetails details(String vendor, Map<String, Object> b) {
        String category = field(b, "category", 1, 24), photo = val(b, "photo"), unit = field(b, "unit", 1, 24);
        require(category.matches("[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N} &’'_-]*"), "Invalid product category.");
        if (photo.isEmpty()) photo = "product";
        require(photo.matches("[a-z0-9][a-z0-9_-]{0,59}"), "Use a local product image key, not a URL or path.");
        return new ProductDetails(vendor, field(b, "name", 2, 90), category, num(b, "price", 1, 100000), unit,
            num(b, "stock", 0, 1000000), field(b, "badge", 0, 24), photo, PHOTOS.getOrDefault(photo, "#e4ebe8"), field(b, "description", 5, 700),
            yes(b, "listed"), grams(unit, num(b, "weightGrams", 1, 100000)));
    }
}
