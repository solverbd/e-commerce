package com.zeronotzeroit.zcommerce.support.controller;

import com.zeronotzeroit.zcommerce.authentication.BearerTokens;
import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.support.service.SupportService;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({URLConstraint.API, URLConstraint.V1})
public class SupportDeskController {
    private final SupportService service;

    public SupportDeskController(SupportService service) {
        this.service = service;
    }

    @PostMapping("/support")
    Object start(HttpServletRequest r) {
        return service.start(r.getRemoteAddr());
    }

    @GetMapping("/support/{id}")
    Object read(@PathVariable String id, HttpServletRequest r) {
        return service.read(id, BearerTokens.read(r));
    }

    @PostMapping("/support/{id}")
    Object send(
        @PathVariable String id,
        @RequestBody Map<String, Object> b,
        HttpServletRequest r
    ) {
        return service.send(id, b, r.getRemoteAddr(), BearerTokens.read(r));
    }

    @GetMapping("/desk")
    Object queue(@AuthenticationPrincipal StaffPrincipal actor) {
        return service.queue(actor);
    }

    @GetMapping("/desk/{id}")
    Object view(
        @PathVariable String id,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.view(id, actor);
    }

    @PostMapping("/desk/{id}")
    Object answer(
        @PathVariable String id,
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.answer(id, b, actor);
    }
}
