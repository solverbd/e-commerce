package com.zeronotzeroit.zcommerce.access.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;
import static com.zeronotzeroit.zcommerce.utility.MarketRules.email;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

import com.zeronotzeroit.zcommerce.access.repository.AccessUserRepository;
import com.zeronotzeroit.zcommerce.access.repository.StaffAccountRepository;
import com.zeronotzeroit.zcommerce.access.service.AuthenticationService;
import com.zeronotzeroit.zcommerce.authentication.*;
import com.zeronotzeroit.zcommerce.config.BootstrapAdmin;
import com.zeronotzeroit.zcommerce.model.SessionGrant;
import com.zeronotzeroit.zcommerce.utility.RequestLimiter;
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
    private final String managerPassword;

    public AuthenticationServiceImpl(AccessUserRepository users, BootstrapAdmin bootstrap, StaffAccountRepository accounts, StaffSessions sessions, RequestLimiter limiter,
            @Value("${app.admin-password}") String managerPassword) {
        this.users = users;
        this.bootstrap = bootstrap;
        this.accounts = accounts;
        this.sessions = sessions;
        this.limiter = limiter;
        this.managerPassword = managerPassword;
        if (managerPassword.isBlank() || managerPassword.length() < 12 || managerPassword.length() > Credentials.MAX_PASSWORD_CHARS) {
            throw new IllegalStateException("Set ADMIN_PASSWORD to a strong password of 12–180 characters for the store.");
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
        String portal = val(body,"portal");
        if ((portal.equals("vendor") && user.role()!=StaffRole.VENDOR) || (portal.equals("staff") && !user.role().storeStaff())) throw invalidCredentials();
        return switch (user.role()) {
            case SUPER_ADMIN -> {
                if (!bootstrap.matches(password)) throw invalidCredentials();
                yield sessions.open(user.role(),user.subject(),user.username(),"");
            }
            case SUPER_MANAGEMENT, MANAGER, ADMIN, ACCOUNTANT, DIGITAL_MARKETER, PRODUCT_MANAGER, CUSTOMER_SERVICE, SALESPERSON -> {
                boolean valid = user.role()==StaffRole.MANAGER && user.subject().equals("manager")
                    ? Credentials.same(managerPassword,password) : Credentials.verify(password,user.credential());
                if (!valid) throw invalidCredentials();
                yield sessions.open(user.role(),user.subject(),user.username(),"");
            }
            case VENDOR -> {
                var account = accounts.vendor(user.subject()).orElseThrow(AuthenticationServiceImpl::invalidCredentials);
                if (!Credentials.verify(password,account.passwordHash())) throw invalidCredentials();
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
