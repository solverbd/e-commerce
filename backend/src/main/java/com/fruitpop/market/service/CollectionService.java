package com.fruitpop.market.service;

import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.model.InventoryEdit;
import com.fruitpop.market.model.PageResult;
import java.util.Map;

public interface CollectionService {
    PageResult<Map<String, Object>> products(Map<String, String> params);
    PageResult<Map<String, Object>> orders(StaffPrincipal staff, Map<String, String> params);
    PageResult<Map<String, Object>> customers(StaffPrincipal staff, Map<String, String> params);
    PageResult<Map<String, Object>> inventory(StaffPrincipal staff, Map<String, String> params);
    PageResult<Map<String, Object>> shops(StaffPrincipal staff, Map<String, String> params);
    PageResult<InventoryEdit> inventoryAudits(StaffPrincipal staff, Map<String, String> params);
}
