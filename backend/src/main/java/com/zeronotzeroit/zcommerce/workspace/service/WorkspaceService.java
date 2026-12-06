package com.zeronotzeroit.zcommerce.workspace.service;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import java.util.Map;

public interface WorkspaceService {

    Object coupons(String mobile, StaffPrincipal actor);

    Object issue(String mobile, Map<String, Object> b, StaffPrincipal actor);

    Object toggleCoupon(String id, Map<String, Object> b, StaffPrincipal actor);

    Map<String, Object> workspace(StaffPrincipal actor, Map<String, String> params);

    Map<String, String> saveVendor(Map<String, Object> b, StaffPrincipal actor);

    Map<String, Boolean> customer(Map<String, Object> b, StaffPrincipal actor);

    Map<String, Boolean> change(String id, Map<String, Object> b, StaffPrincipal actor);

    Map<String, Boolean> pack(String id, StaffPrincipal actor);

    Map<String, Object> dispatch(String id, Map<String, Object> b, StaffPrincipal actor);

    Map<String, Boolean> reconcile(String id, Map<String, Object> b, StaffPrincipal actor);

    Map<String, Boolean> settings(Map<String, Object> b, StaffPrincipal actor);

    Map<String, Boolean> connection(String code, Map<String, Object> b, StaffPrincipal actor);

    Map<String, String> check(String code, StaffPrincipal actor);

    Map<String, Boolean> retry(String id, StaffPrincipal actor);
}
