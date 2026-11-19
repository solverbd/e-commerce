package com.fruitpop.market.controller;

import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.model.SessionGrant;
import com.fruitpop.market.service.AuthenticationService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthenticationController {
    private final AuthenticationService access;
    public AuthenticationController(AuthenticationService access) { this.access = access; }

    @PostMapping("/staff/login")
    SessionGrant login(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return access.login(body, request.getRemoteAddr());
    }

    @PostMapping("/desk/login")
    SessionGrant deskLogin(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return access.deskLogin(body, request.getRemoteAddr());
    }

    @PostMapping("/staff/logout")
    Map<String, Boolean> logout(@RequestAttribute(StaffPrincipal.ATTRIBUTE) StaffPrincipal principal) {
        access.logout(principal);
        return Map.of("ok", true);
    }
}
