package com.zeronotzeroit.zcommerce.catalog.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/** Full catalog edit. The path selects the product; the server supplies identity, audit, color and position. */
public record ProductDto(
    @NotBlank @Size(max = 42) String vendorId, @NotBlank @Size(min = 2, max = 90) String name,
    @NotBlank @Size(max = 24) String category, @NotBlank @Size(max = 24) String unit,
    @Pattern(regexp = "[a-z0-9][a-z0-9_-]{0,59}") String photo, @Size(max = 24) String badge,
    @NotBlank @Size(min = 5, max = 700) String description, @NotNull @Min(1) @Max(100000) Integer price,
    @NotNull @Min(0) @Max(1000000) Integer stock, @NotNull @Min(1) @Max(100000) Integer weightGrams,
    @NotNull Boolean listed, @Min(0) @Max(1000000) Integer previousStock, @Min(0) @Max(1000000) Integer warnAt,
    @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal unitCost, Boolean featured
) {
    /** Explicit allowlist for the existing inventory transaction; never bind/persist a client-supplied entity. */
    public Map<String, Object> fields() {
        var b = new HashMap<String, Object>();
        b.put("vendorId", vendorId); b.put("name", name); b.put("category", category); b.put("unit", unit);
        b.put("photo", photo); b.put("badge", badge); b.put("description", description); b.put("price", price);
        b.put("stock", stock); b.put("weightGrams", weightGrams); b.put("listed", listed);
        if (previousStock != null) b.put("previousStock", previousStock);
        if (warnAt != null) b.put("warnAt", warnAt);
        if (unitCost != null) b.put("unitCost", unitCost);
        if (featured != null) b.put("featured", featured);
        return b;
    }
}
