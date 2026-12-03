package com.fruitpop.market.catalog.repository;

import com.fruitpop.market.catalog.model.InventoryEdit;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryEditRepository extends JpaRepository<InventoryEdit, String> {
    Optional<InventoryEdit> findByProductId(String productId);
}
