package com.fruitpop.market.controller;

import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.dto.*;
import com.fruitpop.market.service.AuthenticationService;
import com.fruitpop.market.utility.URLConstraint.Auth;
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
        String username = login.username().strip();
        var grant = auth.login(Map.of("vendorId", "manager".equals(username) ? "" : username, "password", login.password()), request.getRemoteAddr());
        return LoginResponseDto.from(grant.vendorId().isEmpty() ? "manager" : grant.vendorId(), grant);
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
