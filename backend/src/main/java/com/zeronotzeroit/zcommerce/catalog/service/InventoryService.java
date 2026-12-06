package com.zeronotzeroit.zcommerce.catalog.service;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import java.util.Map;

public interface InventoryService {
    Map<String, Object> details(String id, StaffPrincipal staff);
    void archive(String id, StaffPrincipal staff);
    /** Null id creates a new listing; a supplied id only updates an existing row. */
    String saveProduct(String id, Map<String, Object> fields, StaffPrincipal staff);
}
