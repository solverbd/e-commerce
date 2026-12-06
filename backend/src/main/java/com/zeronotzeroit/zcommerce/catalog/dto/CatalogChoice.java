package com.zeronotzeroit.zcommerce.catalog.dto;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;

import java.util.Map;

/** Narrow editor choices: fetching the next dropdown page must not expose an inventory or vendor record. */
public final class CatalogChoice {

    private CatalogChoice() {}

    public record Shop(String id, String name, boolean active) {
        public static Shop from(Map<String, Object> r) {
            return new Shop(val(r, "id"), val(r, "name"), yes(r, "active"));
        }
    }

    public record Product(
        String id,
        String name,
        String category,
        String vendorName,
        String unit,
        int price,
        int weightGrams,
        String photo,
        String color
    ) {
        public static Product from(Map<String, Object> r) {
            return new Product(
                val(r, "id"),
                val(r, "name"),
                val(r, "category"),
                val(r, "vendorName"),
                val(r, "unit"),
                ((Number) r.get("price")).intValue(),
                ((Number) r.get("weightGrams")).intValue(),
                val(r, "photo"),
                val(r, "color")
            );
        }
    }
}
