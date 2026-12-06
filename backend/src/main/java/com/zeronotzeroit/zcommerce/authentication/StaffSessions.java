package com.zeronotzeroit.zcommerce.authentication;

import com.zeronotzeroit.zcommerce.access.service.RolePolicies;
import com.zeronotzeroit.zcommerce.access.repository.AccessUserRepository;
import com.zeronotzeroit.zcommerce.access.repository.StaffAccountRepository;
import com.zeronotzeroit.zcommerce.model.SessionGrant;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class StaffSessions {
    static final Duration LIFETIME = Duration.ofHours(8);
    private record Session(StaffPrincipal principal, Instant expires, String credentialVersion, int roleRevision) {}
    // Keyed by a random jti, not by the JWT. A valid signature alone never creates a session.
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final RolePolicies roles;
    private final StaffAccountRepository accounts;
    private final AccessUserRepository users;
    private final JwtSessionTokens tokens;
    private final Clock clock;

    StaffSessions(AccessUserRepository users, StaffAccountRepository accounts, JwtSessionTokens tokens, Clock clock, RolePolicies roles) {
        this.roles=roles;
        this.users = users;
        this.accounts = accounts;
        this.tokens = tokens;
        this.clock = clock;
    }

    public SessionGrant open(StaffRole role, String subject, String name, String credentialVersion) {
        String sid = UUID.randomUUID().toString();
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS), expires = now.plus(LIFETIME);
        var user = users.findByRoleAndSubject(role, subject).filter(u -> u.getIsActive()).orElseThrow(JwtSessionTokens::unauthorized);
        var policy=roles.get(role);
        var effective=new java.util.HashSet<>(user.permissions());
        effective.retainAll(policy.permissions());
        var principal = new StaffPrincipal(role, subject, accounts.auditId(role, subject), sid, user.getId(), user.revision(), effective);
        if (role == StaffRole.REPRESENTATIVE) principal.require("desk");
        String jwt = tokens.issue(principal, now, expires);
        sessions.put(sid, new Session(principal, expires, credentialVersion, policy.revision()));
        return new SessionGrant(jwt, "Bearer", expires, role.label(), principal.vendor(), name);
    }

    public StaffPrincipal authenticate(String token) {
        var jwt = tokens.verify(token);
        var session = sessions.get(jwt.getId());
        if (session == null || !session.expires.isAfter(clock.instant())) throw JwtSessionTokens.unauthorized();
        var p = session.principal;
        if (!p.subject().equals(jwt.getSubject()) || !p.role().name().equals(jwt.getClaim("role").asString()) ||
            !session.expires.equals(jwt.getExpiresAtAsInstant())) throw JwtSessionTokens.unauthorized();
        if (!users.existsByIdAndIsActiveTrueAndRevision(p.userId(), p.revision()) || roles.get(p.role()).revision()!=session.roleRevision()) {
            sessions.remove(p.sessionId(), session);
            throw JwtSessionTokens.unauthorized();
        }
        if (p.role() == StaffRole.VENDOR || p.role() == StaffRole.REPRESENTATIVE) {
            var active = p.role() == StaffRole.VENDOR ? accounts.vendor(p.subject()) : accounts.representative(p.subject());
            if (active.isEmpty() || !Credentials.same(active.get().passwordHash(), session.credentialVersion)) {
                sessions.remove(p.sessionId(), session);
                throw JwtSessionTokens.unauthorized();
            }
        }
        return p;
    }

    public void logout(StaffPrincipal principal) { sessions.remove(principal.sessionId()); }

    /** Only committed credential/role changes revoke other requests' sessions. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void revoke(AccountAccessChanged change) {
        sessions.values().removeIf(s -> s.principal.role() == change.role() && s.principal.subject().equals(change.subject()));
    }

    @Scheduled(fixedDelay = 60000)
    void expire() {
        Instant now = clock.instant();
        sessions.values().removeIf(s -> !s.expires.isAfter(now));
    }
}
