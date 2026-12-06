package com.zeronotzeroit.zcommerce.access.controller;

import com.zeronotzeroit.zcommerce.access.dto.LoginDto;
import com.zeronotzeroit.zcommerce.access.dto.LoginResponseDto;
import com.zeronotzeroit.zcommerce.access.service.AuthenticationService;
import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.utility.URLConstraint.Auth;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(Auth.ROOT)
public class AuthController {
    private final AuthenticationService auth;
    public AuthController(AuthenticationService auth) { this.auth = auth; }

    @PostMapping(Auth.LOGIN)
    LoginResponseDto login(@Valid @RequestBody LoginDto login, HttpServletRequest request) {
        String username = login.username().strip().toLowerCase(Locale.ROOT);
        var grant = auth.login(Map.of("username", username, "password", login.password()), request.getRemoteAddr());
        return LoginResponseDto.from(username, grant);
    }
    // Dedicated portals cannot mint a session for the other type of account. /login remains a compatible, role-scoped API.
    @PostMapping("/staff-login")
    LoginResponseDto staff(@Valid @RequestBody LoginDto login, HttpServletRequest request) {
        return loginForPortal(login, request, "staff");
    }
    @PostMapping("/vendor-login")
    LoginResponseDto vendor(@Valid @RequestBody LoginDto login, HttpServletRequest request) {
        return loginForPortal(login, request, "vendor");
    }
    private LoginResponseDto loginForPortal(LoginDto login, HttpServletRequest request, String portal) {
        String name = login.username().strip().toLowerCase(Locale.ROOT);
        return LoginResponseDto.from(name, auth.login(Map.of("username", name, "password", login.password(), "portal", portal), request.getRemoteAddr()));
    }
    @PostMapping(Auth.DESK_LOGIN)
    LoginResponseDto deskLogin(@Valid @RequestBody LoginDto login, HttpServletRequest request) {
        String email = login.username().strip().toLowerCase(Locale.ROOT);
        return LoginResponseDto.from(email, auth.deskLogin(Map.of("email", email, "password", login.password()), request.getRemoteAddr()));
    }
    @PostMapping(Auth.LOGOUT)
    Map<String, Boolean> logout(@AuthenticationPrincipal StaffPrincipal staff) {
        auth.logout(staff);
        return Map.of("ok", true);
    }
}
