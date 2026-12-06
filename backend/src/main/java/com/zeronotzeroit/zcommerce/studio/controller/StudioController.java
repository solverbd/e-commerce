package com.zeronotzeroit.zcommerce.studio.controller;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.studio.service.BusinessStudioService;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({URLConstraint.API + URLConstraint.STUDIO, URLConstraint.V1 + URLConstraint.STUDIO})
public class StudioController {
    private final BusinessStudioService service;

    public StudioController(BusinessStudioService service) {
        this.service = service;
    }

    @GetMapping("/books")
    Object books(@AuthenticationPrincipal StaffPrincipal actor) {
        return service.books(actor);
    }

    @PostMapping("/settle")
    Object settle(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.settle(b, actor);
    }

    @GetMapping("/journal/{id}")
    Object entry(
        @PathVariable String id,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.entry(id, actor);
    }

    @PostMapping("/journal")
    Object post(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.post(b, actor);
    }

    @PostMapping("/journal/{id}/reverse")
    Object reverse(
        @PathVariable String id,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.reverse(id, actor);
    }

    @PostMapping("/close-period")
    Object closePeriod(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.closePeriod(b, actor);
    }

    @PostMapping("/templates")
    Object template(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.template(b, actor);
    }

    @GetMapping("/documents")
    Object docs(@AuthenticationPrincipal StaffPrincipal actor) {
        return service.docs(actor);
    }

    @GetMapping("/documents/{id}")
    Object detail(
        @PathVariable String id,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.detail(id, actor);
    }

    @PostMapping("/documents")
    Object create(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.create(b, actor);
    }

    @PostMapping("/documents/{id}")
    Object update(
        @PathVariable String id,
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.update(id, b, actor);
    }

    @GetMapping("/team")
    Object team(@AuthenticationPrincipal StaffPrincipal actor) {
        return service.team(actor);
    }

    @PostMapping("/team")
    Object person(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.person(b, actor);
    }

    @PostMapping("/attendance")
    Object attendance(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.attendance(b, actor);
    }

    @PostMapping("/payroll")
    Object pay(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.pay(b, actor);
    }

    @GetMapping("/reviews")
    Object reviews(@AuthenticationPrincipal StaffPrincipal actor) {
        return service.reviews(actor);
    }

    @PostMapping("/reviews/{id}")
    Object moderate(
        @PathVariable String id,
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.moderate(id, b, actor);
    }
}
