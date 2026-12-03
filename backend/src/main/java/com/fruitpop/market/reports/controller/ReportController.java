package com.fruitpop.market.reports.controller;

import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.reports.service.ReportService;
import com.fruitpop.market.utility.URLConstraint;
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

    @GetMapping("/{id}")
    Object report(
        @PathVariable String id,
        @RequestParam Map<String, String> q,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return service.report(id, q, actor);
    }
}
