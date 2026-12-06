package com.zeronotzeroit.zcommerce.catalog.dto;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;

import java.math.BigDecimal;
import java.util.Map;

/** Private inventory view. The public shop deliberately has a different projection (no unit cost). */
public record ProductResponse(
    String id,
    String name,
    String vendorId,
    String vendorName,
    String category,
    int price,
    String unit,
    int stock,
    int weightGrams,
    String badge,
    String photo,
    String color,
    String description,
    boolean listed,
    int positionNo,
    boolean featured,
    int warnAt,
    BigDecimal unitCost
) {
    public record Id(String id) {}

    public static ProductResponse from(Map<String, Object> row) {
        return new ProductResponse(
            val(row, "id"),
            val(row, "name"),
            val(row, "vendorId"),
            val(row, "vendorName"),
            val(row, "category"),
            integer(row, "price"),
            val(row, "unit"),
            integer(row, "stock"),
            integer(row, "weightGrams"),
            val(row, "badge"),
            val(row, "photo"),
            val(row, "color"),
            val(row, "description"),
            yes(row, "listed"),
            integer(row, "positionNo"),
            yes(row, "featured"),
            integer(row, "warnAt"),
            new BigDecimal(val(row, "unitCost"))
        );
    }

    private static int integer(Map<String, Object> row, String key) {
        return ((Number) row.get(key)).intValue();
    }
}
