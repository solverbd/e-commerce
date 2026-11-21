package com.fruitpop.market.service.impl;

import static com.fruitpop.market.utility.Inputs.field;

import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.model.*;
import com.fruitpop.market.repository.*;
import com.fruitpop.market.service.CollectionService;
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
        return catalog.visible(studio.policy(), query(params), PageQuery.from(params));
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
    public PageResult<InventoryEdit> inventoryAudits(StaffPrincipal staff, Map<String, String> params) {
        staff.requireManager();
        PageQuery page = PageQuery.from(params);
        var result = audits.findAll(PageRequest.of(page.page(), page.size(), Sort.by(Sort.Direction.DESC, "updateAt", "id")));
        return PageResult.of(result.getContent(), page, result.getTotalElements());
    }
}
