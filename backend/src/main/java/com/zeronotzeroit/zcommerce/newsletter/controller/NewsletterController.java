package com.zeronotzeroit.zcommerce.newsletter.controller;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.newsletter.service.NewsletterService;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({URLConstraint.API, URLConstraint.V1})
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
    Object list(@AuthenticationPrincipal StaffPrincipal actor) {
        return service.list(actor);
    }

    @PostMapping("/staff/studio/news")
    Object campaign(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.campaign(b, actor);
    }

    @PostMapping("/staff/studio/news/{id}/unsubscribe")
    Object optOut(
        @PathVariable String id,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.optOut(id, actor);
    }

    @PostMapping("/staff/studio/news/{id}/retry")
    Object retry(
        @PathVariable String id,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.retry(id, actor);
    }
}
