package com.zeronotzeroit.zcommerce.checkout.controller;

import com.zeronotzeroit.zcommerce.checkout.service.StorefrontService;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({URLConstraint.API, URLConstraint.V1})
public class StoreController {
    private final StorefrontService service;

    public StoreController(StorefrontService service) {
        this.service = service;
    }

    @GetMapping("/vendor-directory")
    Object directory() {
        return service.directory();
    }

    @GetMapping("/store")
    Map<String, Object> store() {
        return service.store();
    }

    @GetMapping({"/products/{id}/reviews", "/fruits/{id}/reviews"})
    Object reviews(@PathVariable String id) {
        return service.reviews(id);
    }

    @PostMapping({"/products/{id}/reviews", "/fruits/{id}/reviews"})
    Object review(
        @PathVariable String id,
        @RequestBody Map<String, Object> b,
        HttpServletRequest r
    ) {
        return service.review(id, b, r.getRemoteAddr());
    }

    @PostMapping("/visits")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void view(HttpServletRequest r) {
        service.view(r.getRemoteAddr());
    }

    @PostMapping("/coupons/preview")
    Object preview(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        return service.preview(b, r.getRemoteAddr());
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> place(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        return service.place(b, r.getRemoteAddr());
    }

    @PostMapping("/orders/track")
    Map<String, Object> track(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        return service.track(b, r.getRemoteAddr());
    }

    @PostMapping("/orders/{id}/cancel-payment")
    Map<String, Object> cancel(@PathVariable("id") String id, @RequestBody Map<String, Object> b) {
        return service.cancel(id, b);
    }
}
