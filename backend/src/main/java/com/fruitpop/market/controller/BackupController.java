package com.fruitpop.market.controller;

import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.service.BackupService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staff/studio/backups")
public class BackupController {
    private final BackupService service;

    public BackupController(BackupService service) {
        this.service = service;
    }

    @GetMapping
    Object list(@RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor) {
        return service.list(actor);
    }

    @PostMapping("/plan")
    Object plan(
        @RequestBody Map<String, Object> b,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) throws Exception {
        return service.plan(b, actor);
    }

    @PostMapping
    Object manual(
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor,
        HttpServletRequest r
    ) {
        return service.manual(actor, r.getRemoteAddr());
    }

    @GetMapping("/{id}")
    ResponseEntity<Resource> download(
        @PathVariable String id,
        @RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal actor
    ) {
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=fruitpop-" + id + ".fpop")
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .body(service.download(id, actor));
    }
}
