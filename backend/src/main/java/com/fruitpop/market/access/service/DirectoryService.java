package com.fruitpop.market.access.service;

import com.fruitpop.market.access.dto.UserDtos.*;
import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.model.PageResult;
import java.util.Map;

public interface DirectoryService {
    void backfill();
    void shop(String shopId);
    void requireCredentialControl(
        StaffPrincipal actor,
        com.fruitpop.market.authentication.StaffRole role,
        String subject
    );
    void syncRepresentative(String employeeId, String email, boolean eligible);
    Detail me(StaffPrincipal actor);
    PageResult<User> list(StaffPrincipal actor, Map<String, String> query);
    Detail detail(StaffPrincipal actor, String id);
    Detail create(StaffPrincipal actor, Create input);
    Detail policy(StaffPrincipal actor, String id, Policy input);
    Detail email(StaffPrincipal actor, String id, EmailChange input);
}
