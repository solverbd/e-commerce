package com.zeronotzeroit.zcommerce.support.service;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import java.util.Map;

public interface SupportService {

    Object start(String clientAddress);

    Object read(String id, String threadToken);

    Object send(
        String id,
        Map<String, Object> b,
        String clientAddress,
        String threadToken
    );

    Object queue(StaffPrincipal actor);

    Object view(String id, StaffPrincipal actor);

    Object answer(String id, Map<String, Object> b, StaffPrincipal actor);
}
