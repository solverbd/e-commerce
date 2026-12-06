package com.zeronotzeroit.zcommerce.support.service;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import java.util.Map;

public interface SupportService {

    Object start(String clientAddress);

    Object startFor(String buyer,String address);
    Object buyerThreads(String buyer);
    Object readFor(String buyer,String thread);
    Object sendFor(String buyer,String thread,Map<String,Object> body,String address);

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
