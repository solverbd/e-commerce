package com.zeronotzeroit.zcommerce.studio.service;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import java.util.Map;

public interface BusinessStudioService {

    Object books(StaffPrincipal actor);

    Object settle(Map<String, Object> b, StaffPrincipal actor);

    Object entry(String id, StaffPrincipal actor);

    Object post(Map<String, Object> b, StaffPrincipal actor);

    Object reverse(String id, StaffPrincipal actor);

    Object closePeriod(Map<String, Object> b, StaffPrincipal actor);

    Object template(Map<String, Object> b, StaffPrincipal actor);

    Object docs(StaffPrincipal actor);

    Object detail(String id, StaffPrincipal actor);

    Object create(Map<String, Object> b, StaffPrincipal actor);

    Object update(String id, Map<String, Object> b, StaffPrincipal actor);

    Object team(StaffPrincipal actor);

    Object person(Map<String, Object> b, StaffPrincipal actor);

    Object attendance(Map<String, Object> b, StaffPrincipal actor);

    Object pay(Map<String, Object> b, StaffPrincipal actor);

    Object reviews(StaffPrincipal actor);

    Object moderate(String id, Map<String, Object> b, StaffPrincipal actor);
}
