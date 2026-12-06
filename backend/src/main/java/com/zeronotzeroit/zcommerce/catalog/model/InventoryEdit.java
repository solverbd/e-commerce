package com.zeronotzeroit.zcommerce.catalog.model;

import com.zeronotzeroit.zcommerce.model.BaseModel;
import jakarta.persistence.*;

/** First and most recent staff edit, separate from stock reservations or legacy catalog keys. */
@Entity
@Table(name = "inventory_edits")
public class InventoryEdit extends BaseModel {
    @Column(name = "product_id", nullable = false, updatable = false, unique = true, length = 42)
    private String productId;
    @Column(name = "revision_no", nullable = false)
    private int revision;

    protected InventoryEdit() {}
    public InventoryEdit(String productId) { this.productId = productId; }
    public void recordEdit() { revision++; }
    public String getProductId() { return productId; }
    public int getRevision() { return revision; }
}
