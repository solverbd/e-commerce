package com.zeronotzeroit.zcommerce.checkout.service;

import java.util.Map;

public interface StorefrontService {

    Object directory();

    Map<String, Object> store();

    Object reviews(String id);

    Object review(String id, Map<String, Object> b, String clientAddress);

    void view(String clientAddress);

    Object preview(Map<String, Object> b, String clientAddress);

    default Map<String,Object> place(Map<String,Object> b, String address) { return place(b,address,null); }

    Map<String, Object> place(Map<String, Object> b, String clientAddress, String buyerId);

    Map<String, Object> track(Map<String, Object> b, String clientAddress);

    Map<String, Object> cancel(String id, Map<String, Object> b);
}
