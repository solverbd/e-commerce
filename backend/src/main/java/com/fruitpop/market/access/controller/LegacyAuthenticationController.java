package com.fruitpop.market.access.controller;

import com.fruitpop.market.access.service.AuthenticationService;
import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.model.SessionGrant;
import com.fruitpop.market.utility.URLConstraint;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Legacy request/response shape. Both login APIs share the same authentication and sessions. */
@RestController
@RequestMapping(URLConstraint.API)
class LegacyAuthenticationController {
    private final AuthenticationService access;
    LegacyAuthenticationController(AuthenticationService access) { this.access = access; }

    @PostMapping("/staff/login")
    SessionGrant login(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return access.login(body, request.getRemoteAddr());
    }

    @PostMapping("/desk/login")
    SessionGrant deskLogin(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return access.deskLogin(body, request.getRemoteAddr());
    }

    @PostMapping("/staff/logout")
    Map<String, Boolean> logout(@AuthenticationPrincipal StaffPrincipal principal) {
        access.logout(principal);
        return Map.of("ok", true);
    }
}
