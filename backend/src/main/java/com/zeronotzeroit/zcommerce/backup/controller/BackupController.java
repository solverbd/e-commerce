package com.zeronotzeroit.zcommerce.backup.controller;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.backup.service.BackupService;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({URLConstraint.API + URLConstraint.BACKUPS, URLConstraint.V1 + URLConstraint.BACKUPS})
public class BackupController {
    private final BackupService service;

    public BackupController(BackupService service) {
        this.service = service;
    }

    @GetMapping
    Object list(@AuthenticationPrincipal StaffPrincipal actor) {
        return service.list(actor);
    }

    @PostMapping("/plan")
    Object plan(
        @RequestBody Map<String, Object> b,
        @AuthenticationPrincipal StaffPrincipal actor
    ) throws Exception {
        return service.plan(b, actor);
    }

    @PostMapping
    Object manual(
        @AuthenticationPrincipal StaffPrincipal actor,
        HttpServletRequest r
    ) {
        return service.manual(actor, r.getRemoteAddr());
    }

    @GetMapping("/{id}")
    ResponseEntity<Resource> download(
        @PathVariable String id,
        @AuthenticationPrincipal StaffPrincipal actor
    ) {
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=zcommerce-" + id + ".fpop")
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .body(service.download(id, actor));
    }
}
