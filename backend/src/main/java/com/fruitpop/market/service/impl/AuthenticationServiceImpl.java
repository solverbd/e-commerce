package com.fruitpop.market.service.impl;

import static com.fruitpop.market.utility.Inputs.*;
import static com.fruitpop.market.utility.MarketRules.email;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

import com.fruitpop.market.authentication.*;
import com.fruitpop.market.model.SessionGrant;
import com.fruitpop.market.repository.StaffAccountRepository;
import com.fruitpop.market.service.AuthenticationService;
import com.fruitpop.market.utility.RequestLimiter;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class AuthenticationServiceImpl implements AuthenticationService {
    private final StaffAccountRepository accounts;
    private final StaffSessions sessions;
    private final RequestLimiter limiter;
    private final boolean demo;
    private final String managerPassword;

    AuthenticationServiceImpl(StaffAccountRepository accounts, StaffSessions sessions, RequestLimiter limiter,
            @Value("${app.demo}") boolean demo, @Value("${app.admin-password}") String managerPassword) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.limiter = limiter;
        this.demo = demo;
        this.managerPassword = managerPassword;
        if (!demo && (managerPassword.isBlank() || managerPassword.length() < 12 || managerPassword.length() > Credentials.MAX_PASSWORD_CHARS)) {
            throw new IllegalStateException("Set ADMIN_PASSWORD to a strong password of 12–180 characters for a non-demo deployment.");
        }
    }

    @Override
    public SessionGrant login(Map<String, Object> body, String address) {
        limiter.limit(address, "login", 20);
        String shop = val(body, "vendorId"), password = Credentials.password(body, "password");
        if (shop.isEmpty()) {
            if (!demo && !Credentials.same(managerPassword, password)) throw invalidCredentials();
            return sessions.open(StaffRole.MANAGER, "manager", "", "");
        }
        var account = accounts.vendor(shop).orElseThrow(AuthenticationServiceImpl::invalidCredentials);
        if (!demo && !Credentials.verify(password, account.passwordHash())) throw invalidCredentials();
        return sessions.open(StaffRole.VENDOR, account.id(), account.name(), account.passwordHash());
    }

    @Override
    public SessionGrant deskLogin(Map<String, Object> body, String address) {
        limiter.limit(address, "deskLogin", 12);
        var account = accounts.representativeByEmail(email(body)).orElseThrow(AuthenticationServiceImpl::invalidCredentials);
        if (!Credentials.verify(Credentials.password(body, "password"), account.passwordHash())) throw invalidCredentials();
        return sessions.open(StaffRole.REPRESENTATIVE, account.id(), account.name(), account.passwordHash());
    }

    private static ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(UNAUTHORIZED, "Incorrect workspace credentials.");
    }

    @Override
    public void logout(StaffPrincipal principal) { sessions.logout(principal); }
}
