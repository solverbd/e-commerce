package com.zeronotzeroit.zcommerce.payments.service;

import java.util.Map;

public interface PaymentService {

    Map<String, Object> start(String id, Map<String, Object> b);

    Map<String, Object> demo(String id, Map<String, Object> b);

    Map<String, Boolean> ipn(Map<String, String> b);

    String result(String outcome, Map<String, String> b);
}
