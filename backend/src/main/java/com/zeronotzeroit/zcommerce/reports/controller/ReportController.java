package com.zeronotzeroit.zcommerce.reports.controller;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.reports.service.ReportService;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({URLConstraint.API + URLConstraint.REPORTS, URLConstraint.V1 + URLConstraint.REPORTS})
public class ReportController {
    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping
    Object list(@AuthenticationPrincipal StaffPrincipal actor) {
        return service.list(actor);
    }

    @PostMapping("/{id}/generate")
    Object generate(@PathVariable String id, @RequestParam Map<String,String> q,
            @RequestBody Map<String,String> body, @AuthenticationPrincipal StaffPrincipal actor) {
        return service.generate(id,q,com.zeronotzeroit.zcommerce.utility.Inputs.field(body,"requestKey",32,64),actor);
    }

    @GetMapping("/{id}")
    Object report(
        @PathVariable String id,
        @RequestParam Map<String, String> q,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.report(id, q, actor);
    }
}
