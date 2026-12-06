package com.zeronotzeroit.zcommerce.collections.service;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.catalog.dto.CatalogChoice;
import com.zeronotzeroit.zcommerce.catalog.dto.InventoryAuditResponse;
import com.zeronotzeroit.zcommerce.model.PageResult;
import java.util.Map;

public interface CollectionService {
    PageResult<Map<String, Object>> products(Map<String, String> params);
    PageResult<Map<String, Object>> orders(StaffPrincipal staff, Map<String, String> params);
    PageResult<Map<String, Object>> customers(StaffPrincipal staff, Map<String, String> params);
    PageResult<Map<String, Object>> inventory(StaffPrincipal staff, Map<String, String> params);
    PageResult<Map<String, Object>> shops(StaffPrincipal staff, Map<String, String> params);
    PageResult<InventoryAuditResponse> inventoryAudits(StaffPrincipal staff, Map<String, String> params);
    PageResult<CatalogChoice.Shop> shopChoices(StaffPrincipal staff,Map<String,String> params);
    PageResult<CatalogChoice.Product> productChoices(StaffPrincipal staff,Map<String,String> params);
}
