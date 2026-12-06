package com.zeronotzeroit.zcommerce.collections.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.field;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.catalog.dto.CatalogChoice;
import com.zeronotzeroit.zcommerce.catalog.dto.InventoryAuditResponse;
import com.zeronotzeroit.zcommerce.catalog.repository.CatalogRepository;
import com.zeronotzeroit.zcommerce.catalog.repository.InventoryEditRepository;
import com.zeronotzeroit.zcommerce.collections.service.CollectionService;
import com.zeronotzeroit.zcommerce.model.*;
import com.zeronotzeroit.zcommerce.repository.*;
import com.zeronotzeroit.zcommerce.studio.service.impl.Studio;
import com.zeronotzeroit.zcommerce.workspace.repository.WorkspaceListsRepository;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
class CollectionServiceImpl implements CollectionService {
    private final CatalogRepository catalog;
    private final WorkspaceListsRepository lists;
    private final InventoryEditRepository audits;
    private final Studio studio;

    CollectionServiceImpl(CatalogRepository catalog, WorkspaceListsRepository lists, InventoryEditRepository audits, Studio studio) {
        this.catalog = catalog;
        this.lists = lists;
        this.audits = audits;
        this.studio = studio;
    }

    private static String scope(StaffPrincipal staff) {
        staff.workspace();
        return staff.admin() ? null : staff.subject();
    }

    private static String query(Map<String, String> params) { return field(params, "q", 0, 120); }

    @Override
    public PageResult<Map<String, Object>> products(Map<String, String> params) {
        return catalog.visible(studio.policy(), query(params), field(params,"category",0,24), PageQuery.from(params));
    }

    @Override
    public PageResult<Map<String, Object>> orders(StaffPrincipal staff, Map<String, String> params) {
        return lists.orders(scope(staff), query(params), field(params, "status", 0, 24), PageQuery.from(params));
    }

    @Override
    public PageResult<Map<String, Object>> customers(StaffPrincipal staff, Map<String, String> params) {
        staff.requireManager();
        return lists.customers(query(params), PageQuery.from(params));
    }

    @Override
    public PageResult<Map<String, Object>> inventory(StaffPrincipal staff, Map<String, String> params) {
        return catalog.inventory(scope(staff), query(params), field(params, "status", 0, 24), PageQuery.from(params));
    }

    @Override
    public PageResult<Map<String, Object>> shops(StaffPrincipal staff, Map<String, String> params) {
        return catalog.shops(scope(staff), query(params), PageQuery.from(params));
    }

    @Override
    public PageResult<InventoryAuditResponse> inventoryAudits(StaffPrincipal staff, Map<String, String> params) {
        staff.requireManager();
        PageQuery page = PageQuery.from(params);
        var result = audits.findAll(PageRequest.of(page.page(), page.size(), Sort.by(Sort.Direction.DESC, "updateAt", "id")));
        return PageResult.of(result.map(InventoryAuditResponse::from).getContent(), page, result.getTotalElements());
    }
    @Override public PageResult<CatalogChoice.Shop> shopChoices(StaffPrincipal staff,Map<String,String> params) {
        if (!staff.can("inventory")) staff.require("settings");
        return shops(staff,params).map(CatalogChoice.Shop::from);
    }
    @Override public PageResult<CatalogChoice.Product> productChoices(StaffPrincipal staff,Map<String,String> params) {
        String purpose = field(params,"purpose",1,24);
        com.zeronotzeroit.zcommerce.utility.Inputs.require(java.util.Set.of("documents","poster").contains(purpose),"Unknown editor.");
        staff.require(purpose);
        var page = "poster".equals(purpose) && staff.can("inventory") ? inventory(staff,params) :
            catalog.sellable(studio.policy(),scope(staff),PageQuery.from(params));
        return page.map(CatalogChoice.Product::from);
    }
}
