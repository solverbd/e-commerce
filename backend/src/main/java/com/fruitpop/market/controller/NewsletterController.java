package com.fruitpop.market.controller;

import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.service.NewsletterService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class NewsletterController {
    private final NewsletterService service;

    public NewsletterController(NewsletterService service) {
        this.service = service;
    }

    @PostMapping("/newsletter/subscribe")
    Object subscribe(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        return service.subscribe(b, r.getRemoteAddr());
    }

    @PostMapping("/newsletter/confirm")
    Object confirm(@RequestBody Map<String, Object> b) {
        return service.confirm(b);
    }

    @PostMapping("/newsletter/unsubscribe")
    Object stop(@RequestBody Map<String, Object> b) {
        return service.stop(b);
    }

    @GetMapping("/staff/studio/news")
    Object list(@RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor) {
        return service.list(actor);
    }

    @PostMapping("/staff/studio/news")
    Object campaign(
        @RequestBody Map<String, Object> b,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.campaign(b, actor);
    }

    @PostMapping("/staff/studio/news/{id}/unsubscribe")
    Object optOut(
        @PathVariable String id,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.optOut(id, actor);
    }

    @PostMapping("/staff/studio/news/{id}/retry")
    Object retry(
        @PathVariable String id,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.retry(id, actor);
    }
}
