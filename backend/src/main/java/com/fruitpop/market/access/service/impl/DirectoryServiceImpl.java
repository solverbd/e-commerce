package com.fruitpop.market.access.service.impl;

import static com.fruitpop.market.utility.Inputs.*;

import com.fruitpop.market.access.dto.UserDtos.*;
import com.fruitpop.market.access.model.*;
import com.fruitpop.market.access.repository.*;
import com.fruitpop.market.access.service.DirectoryService;
import com.fruitpop.market.authentication.*;
import com.fruitpop.market.config.BootstrapAdmin;
import com.fruitpop.market.model.*;
import java.util.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
class DirectoryServiceImpl implements DirectoryService {

    private final AccessUserRepository users;
    private final StaffAccountRepository legacy;
    private final BootstrapAdmin bootstrap;
    private final ApplicationEventPublisher events;

    DirectoryServiceImpl(
        AccessUserRepository users,
        StaffAccountRepository legacy,
        BootstrapAdmin bootstrap,
        ApplicationEventPublisher events
    ) {
        this.users = users;
        this.legacy = legacy;
        this.bootstrap = bootstrap;
        this.events = events;
    }

    private static String canonical(String s) {
        return s.strip().toLowerCase(Locale.ROOT);
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found.");
    }

    private static void allowed(StaffRole role, Set<String> grants) {
        require(Features.ceiling(role).containsAll(grants), "Permission outside the role's allowed features.");
    }

    private AccessUser provision(StaffRole role, String subject, String username, String address) {
        return users
            .findByRoleAndSubject(role, subject)
            .orElseGet(() -> {
                String email = address == null ? UUID.randomUUID() + "@accounts.invalid" : canonical(address);
                var u = new AccessUser(canonical(username), email, role, subject, null, Features.ceiling(role));
                // A migration has no staff session. Record a distinct system actor rather than inventing a manager.
                int system = legacy.provisioningActor();
                u.setCreatedBy(system);
                u.setUpdateBy(system);
                return users.saveAndFlush(u);
            });
    }

    @Override
    public void backfill() {
        provision(StaffRole.MANAGER, "manager", "manager", null);
        if (!bootstrap.email().isEmpty()) {
            var root = provision(StaffRole.SUPER_ADMIN, "superadmin", "superadmin", bootstrap.email());
            if (!root.email().equals(bootstrap.email())) {
                root.changeEmail(bootstrap.email());
                root.setUpdateBy(legacy.provisioningActor());
            }
        }
        for (String id : legacy.unmappedShops()) shop(id);
        for (var rep : legacy.unmappedReps()) representative((String) rep.get("id"), (String) rep.get("email"));
    }

    /** Changing a subordinate's credentials must not confer access the administrator cannot delegate. */
    @Override
    public void requireCredentialControl(StaffPrincipal actor, StaffRole role, String subject) {
        actor.requireManages(role);
        users
            .findByRoleAndSubject(role, subject)
            .map(AccessUser::permissions)
            .orElse(Features.ceiling(role))
            .forEach(actor::require);
    }

    @Override
    public void shop(String shopId) {
        provision(StaffRole.VENDOR, shopId, shopId, null);
    }

    @Override
    public void representative(String employeeId, String email) {
        var u = provision(StaffRole.REPRESENTATIVE, employeeId, "desk." + employeeId, email);
        if (!u.email().equals(canonical(email))) u.changeEmail(canonical(email));
    }

    @Override
    @Transactional(readOnly = true)
    public Detail me(StaffPrincipal actor) {
        return Detail.from(users.findById(actor.userId()).orElseThrow(DirectoryServiceImpl::missing));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<User> list(StaffPrincipal actor, Map<String, String> params) {
        var roles = actor.managedRoles();
        var page = PageQuery.from(params);
        String q = field(params, "q", 0, 120);
        var data = users.search(roles, q, PageRequest.of(page.page(), page.size(), Sort.by("username", "id")));
        return PageResult.of(data.map(User::from).getContent(), page, data.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Detail detail(StaffPrincipal actor, String id) {
        var u = users.findById(id).orElseThrow(DirectoryServiceImpl::missing);
        actor.requireManages(u.role());
        return manageable(actor, u);
    }

    @Override
    public Detail create(StaffPrincipal actor, Create b) {
        actor.requireManages(b.role());
        require(
            b.role() == StaffRole.MANAGER || b.role() == StaffRole.SUPER_MANAGEMENT,
            "Choose a management role. Shops and representatives use their existing onboarding."
        );
        String name = canonical(b.username()),
            subject = UUID.randomUUID().toString();
        require(
            !name.equals("superadmin") && !name.equals("manager") && !name.startsWith("desk."),
            "Reserved username."
        );
        allowed(b.role(), b.permissions());
        b.permissions().forEach(actor::require);
        return manageable(
            actor,
            users.saveAndFlush(
                new AccessUser(
                    name,
                    canonical(b.email()),
                    b.role(),
                    subject,
                    Credentials.hash(b.password()),
                    b.permissions()
                )
            )
        );
    }

    private AccessUser editable(StaffPrincipal actor, String id) {
        var u = users.lockById(id).orElseThrow(DirectoryServiceImpl::missing);
        actor.requireManages(u.role());
        return u;
    }

    private Detail manageable(StaffPrincipal actor, AccessUser u) {
        var assignable = new HashSet<>(Features.ceiling(u.role()));
        assignable.retainAll(actor.permissions());
        return new Detail(User.from(u), u.permissions(), Set.copyOf(assignable));
    }

    @Override
    public Detail policy(StaffPrincipal actor, String id, Policy b) {
        var u = editable(actor, id);
        allowed(u.role(), b.permissions());
        b.permissions().forEach(actor::require);
        u.setPolicy(b.permissions(), b.active());
        users.flush();
        events.publishEvent(new AccountAccessChanged(u.role(), u.subject()));
        return manageable(actor, u);
    }

    @Override
    public Detail email(StaffPrincipal actor, String id, EmailChange b) {
        var u = editable(actor, id);
        require(u.role() != StaffRole.REPRESENTATIVE, "Change representative email in the employee record.");
        u.changeEmail(canonical(b.email()));
        users.flush();
        return manageable(actor, u);
    }
}
