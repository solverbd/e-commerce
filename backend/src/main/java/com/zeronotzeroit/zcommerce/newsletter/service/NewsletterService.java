package com.zeronotzeroit.zcommerce.newsletter.service;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import java.util.Map;

public interface NewsletterService {

    Object subscribe(Map<String, Object> b, String clientAddress);

    Object confirm(Map<String, Object> b);

    Object stop(Map<String, Object> b);

    Object list(StaffPrincipal actor);

    Object campaign(Map<String, Object> b, StaffPrincipal actor);

    Object optOut(String id, StaffPrincipal actor);

    Object retry(String id, StaffPrincipal actor);
}
