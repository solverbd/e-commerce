package com.fruitpop.market.controller;

import com.fruitpop.market.service.PaymentService;
import java.net.URI;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    @PostMapping("/{id}/start")
    Map<String, Object> start(@PathVariable("id") String id, @RequestBody Map<String, Object> b) {
        return service.start(id, b);
    }

    @PostMapping("/{id}/demo-confirm")
    Map<String, Object> demo(@PathVariable("id") String id, @RequestBody Map<String, Object> b) {
        return service.demo(id, b);
    }

    @PostMapping("/ipn")
    Map<String, Boolean> ipn(@RequestParam Map<String, String> b) {
        return service.ipn(b);
    }

    @PostMapping("/return/{outcome}")
    ResponseEntity<Void> result(
        @PathVariable("outcome") String outcome,
        @RequestParam Map<String, String> b
    ) {
        return ResponseEntity.status(303).location(URI.create(service.result(outcome, b))).build();
    }
}
