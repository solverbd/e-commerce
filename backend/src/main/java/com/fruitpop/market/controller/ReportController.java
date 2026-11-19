package com.fruitpop.market.controller;

import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.service.ReportService;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staff/reports")
public class ReportController {
    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping
    Object list(@RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor) {
        return service.list(actor);
    }

    @GetMapping("/{id}")
    Object report(
        @PathVariable String id,
        @RequestParam Map<String, String> q,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return service.report(id, q, actor);
    }
}
