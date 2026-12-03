package com.fruitpop.market.access.service.impl;

import static com.fruitpop.market.utility.Inputs.*;
import static com.fruitpop.market.utility.MarketRules.email;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

import com.fruitpop.market.access.repository.AccessUserRepository;
import com.fruitpop.market.access.repository.StaffAccountRepository;
import com.fruitpop.market.access.service.AuthenticationService;
import com.fruitpop.market.authentication.*;
import com.fruitpop.market.config.BootstrapAdmin;
import com.fruitpop.market.model.SessionGrant;
import com.fruitpop.market.utility.RequestLimiter;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthenticationServiceImpl implements AuthenticationService {
    private final AccessUserRepository users;
    private final BootstrapAdmin bootstrap;
    private final StaffAccountRepository accounts;
    private final StaffSessions sessions;
    private final RequestLimiter limiter;
    private final boolean demo;
    private final String managerPassword;

    public AuthenticationServiceImpl(AccessUserRepository users, BootstrapAdmin bootstrap, StaffAccountRepository accounts, StaffSessions sessions, RequestLimiter limiter,
            @Value("${app.demo}") boolean demo, @Value("${app.admin-password}") String managerPassword) {
        this.users = users;
        this.bootstrap = bootstrap;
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
        String username = val(body,"username");
        if (username.isEmpty()) username = shop.isEmpty() ? "manager" : shop;
        var user = users.findByUsername(username.toLowerCase(java.util.Locale.ROOT)).filter(u -> u.getIsActive())
            .orElseThrow(AuthenticationServiceImpl::invalidCredentials);
        return switch (user.role()) {
            case SUPER_ADMIN -> {
                if (!bootstrap.matches(password)) throw invalidCredentials();
                yield sessions.open(user.role(),user.subject(),user.username(),"");
            }
            case SUPER_MANAGEMENT, MANAGER -> {
                boolean valid = user.role()==StaffRole.MANAGER && user.subject().equals("manager")
                    ? demo || Credentials.same(managerPassword,password) : Credentials.verify(password,user.credential());
                if (!valid) throw invalidCredentials();
                yield sessions.open(user.role(),user.subject(),user.username(),"");
            }
            case VENDOR -> {
                var account = accounts.vendor(user.subject()).orElseThrow(AuthenticationServiceImpl::invalidCredentials);
                if (!demo && !Credentials.verify(password,account.passwordHash())) throw invalidCredentials();
                yield sessions.open(user.role(),account.id(),account.name(),account.passwordHash());
            }
            case REPRESENTATIVE -> throw invalidCredentials(); // separate support desk login
        };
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
