package com.fruitpop.market.service;

import com.fruitpop.market.authentication.StaffPrincipal;
import java.util.Map;

public interface InventoryService {
    String saveProduct(Map<String, Object> fields, StaffPrincipal staff);
}
