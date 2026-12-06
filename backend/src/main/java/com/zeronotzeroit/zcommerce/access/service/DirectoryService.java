package com.zeronotzeroit.zcommerce.access.service;

import com.zeronotzeroit.zcommerce.access.dto.UserDtos.*;
import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.model.PageResult;
import java.util.Map;

public interface DirectoryService {
    void backfill();
    void shop(String shopId);
    void requireCredentialControl(
        StaffPrincipal actor,
        com.zeronotzeroit.zcommerce.authentication.StaffRole role,
        String subject
    );
    void syncRepresentative(String employeeId, String email, boolean eligible);
    Detail me(StaffPrincipal actor);
    PageResult<User> list(StaffPrincipal actor, Map<String, String> query);
    Detail detail(StaffPrincipal actor, String id);
    Detail create(StaffPrincipal actor, Create input);
    Detail policy(StaffPrincipal actor, String id, Policy input);
    Detail reassign(StaffPrincipal actor, String id, RoleChange input);
    Detail email(StaffPrincipal actor, String id, EmailChange input);
}
