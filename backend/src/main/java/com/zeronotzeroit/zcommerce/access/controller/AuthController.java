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
