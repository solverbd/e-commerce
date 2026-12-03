package com.fruitpop.market.catalog.dto;

import com.fruitpop.market.catalog.model.InventoryEdit;
import java.time.LocalDateTime;

/** Stable wire projection; persistence fields added later are not exposed automatically. */
public record InventoryAuditResponse(
    String id,
    String productId,
    int revision,
    Integer createdBy,
    LocalDateTime createdAt,
    Integer updateBy,
    LocalDateTime updateAt,
    Boolean isActive
) {
    public static InventoryAuditResponse from(InventoryEdit e) {
        return new InventoryAuditResponse(
            e.getId(),
            e.getProductId(),
            e.getRevision(),
            e.getCreatedBy(),
            e.getCreatedAt(),
            e.getUpdateBy(),
            e.getUpdateAt(),
            e.getIsActive()
        );
    }
}
