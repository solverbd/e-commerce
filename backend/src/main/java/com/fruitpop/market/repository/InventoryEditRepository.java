package com.fruitpop.market.repository;

import com.fruitpop.market.model.InventoryEdit;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryEditRepository extends JpaRepository<InventoryEdit, String> {
    Optional<InventoryEdit> findByProductId(String productId);
}
