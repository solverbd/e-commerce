package com.fruitpop.market;

import static com.fruitpop.market.Data.*;

import java.net.URI;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
class PaymentController {

    final Orders orders;
    final Connections ports;

    PaymentController(Orders orders, Connections ports) {
        this.orders = orders;
        this.ports = ports;
    }

    @PostMapping("/{id}/start")
    Map<String, Object> start(@PathVariable("id") String id, @RequestBody Map<String, Object> b) {
        var o = orders.authorized(id, val(b, "token"));
        require("Awaiting payment".equals(o.get("status")), "This order is not waiting for payment.");
        if ("demo".equals(o.get("paymentMode"))) return Map.of("demo", true);
        try {
            return Map.of("url", ports.startPayment(o));
        } catch (Exception e) {
            throw bad("Payment gateway unavailable. Your order is saved; retry from Track order.");
        }
    }

    @PostMapping("/{id}/demo-confirm")
    Map<String, Object> demo(@PathVariable("id") String id, @RequestBody Map<String, Object> b) {
        orders.authorized(id, val(b, "token"));
        orders.paid(id, "demo");
        return orders.receipt(orders.get(id), false);
    }

    private void verify(Map<String, String> b) {
        String id = field(b, "tran_id", 4, 30),
            v = field(b, "val_id", 1, 120);
        var o = orders.get(id);
        require("live".equals(o.get("paymentMode")), "Not a live payment.");
        try {
            require(ports.verified(o, v), "Payment could not be verified.");
            orders.paid(id, "live");
        } catch (Exception e) {
            throw bad("Payment has not been verified. Contact the store with your transaction reference.");
        }
    }

    @PostMapping("/ipn")
    Map<String, Boolean> ipn(@RequestParam Map<String, String> b) {
        verify(b);
        return Map.of("verified", true);
    }

    @PostMapping("/return/{outcome}")
    ResponseEntity<Void> result(
        @PathVariable("outcome") String outcome,
        @RequestParam Map<String, String> b
    ) {
        if (outcome.equals("success")) verify(b);
        String id = val(b, "tran_id");
        return ResponseEntity.status(303)
            .location(URI.create("/#track" + (id.matches("FP-[0-9A-F]{12}") ? "/" + id : "")))
            .build();
    }
}
