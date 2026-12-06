package com.zeronotzeroit.zcommerce.catalog.repository;

import com.zeronotzeroit.zcommerce.catalog.model.InventoryEdit;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryEditRepository extends JpaRepository<InventoryEdit, String> {
    Optional<InventoryEdit> findByProductId(String productId);
}
