package com.zeronotzeroit.zcommerce.payments.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;

import com.zeronotzeroit.zcommerce.checkout.service.impl.Orders;
import com.zeronotzeroit.zcommerce.integrations.Connections;
import com.zeronotzeroit.zcommerce.payments.service.PaymentService;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
class PaymentServiceImpl implements PaymentService {

    final Orders orders;
    final Connections ports;

    PaymentServiceImpl(Orders orders, Connections ports) {
        this.orders = orders;
        this.ports = ports;
    }

    @Override
    public Map<String, Object> start(String id, Map<String, Object> b) {
        var o = orders.authorized(id, val(b, "token"));
        require("Awaiting payment".equals(o.get("status")), "This order is not waiting for payment.");
        if ("demo".equals(o.get("paymentMode"))) return Map.of("demo", true);
        try {
            return Map.of("url", ports.startPayment(o));
        } catch (Exception e) {
            throw bad("Payment gateway unavailable. Your order is saved; retry from Track order.");
        }
    }

    @Override
    public Map<String, Object> demo(String id, Map<String, Object> b) {
        orders.authorized(id, val(b, "token"));
        orders.paid(id, "demo");
        return orders.receipt(orders.get(id), false);
    }

    private void verify(Map<String, String> b) {
        String id = field(b, "tran_id", 4, 30),
            v = field(b, "val_id", 1, 120);
        var o = orders.get(id);
        ports.routes().checkPayment(val(o, "paymentMode"));
        try {
            require(ports.verified(o, v), "Payment could not be verified.");
            orders.paid(id, val(o, "paymentMode"));
        } catch (Exception e) {
            throw bad("Payment has not been verified. Contact the store with your transaction reference.");
        }
    }

    @Override
    public Map<String, Boolean> ipn(Map<String, String> b) {
        verify(b);
        return Map.of("verified", true);
    }

    @Override
    public String result(String outcome, Map<String, String> b) {
        if (outcome.equals("success")) verify(b);
        String id = val(b, "tran_id");
        return "/#track" + (id.matches("(?:ZC|FP)-[0-9A-F]{12}") ? "/" + id : "");
    }
}
