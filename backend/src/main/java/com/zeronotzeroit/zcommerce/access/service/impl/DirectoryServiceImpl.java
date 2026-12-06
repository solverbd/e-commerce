package com.zeronotzeroit.zcommerce.access.service.impl;

import com.zeronotzeroit.zcommerce.access.service.RolePolicies;
import static com.zeronotzeroit.zcommerce.utility.Inputs.*;

import com.zeronotzeroit.zcommerce.access.dto.UserDtos.*;
import com.zeronotzeroit.zcommerce.access.model.*;
import com.zeronotzeroit.zcommerce.access.repository.*;
import com.zeronotzeroit.zcommerce.access.service.DirectoryService;
import com.zeronotzeroit.zcommerce.authentication.*;
import com.zeronotzeroit.zcommerce.config.BootstrapAdmin;
import com.zeronotzeroit.zcommerce.model.*;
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

    private final RolePolicies roles;
    private final AccessUserRepository users;
    private final StaffAccountRepository legacy;
    private final BootstrapAdmin bootstrap;
    private final ApplicationEventPublisher events;

    DirectoryServiceImpl(
        AccessUserRepository users,
        StaffAccountRepository legacy,
        BootstrapAdmin bootstrap,
        ApplicationEventPublisher events, RolePolicies roles
    ) {
        this.users = users;
        this.legacy = legacy;
        this.bootstrap = bootstrap;
        this.roles = roles;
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
        // Repair rows left by earlier versions before provisioning another account at a released address.
        legacy.clearDormantDeskCredentials();
        for (String id : legacy.formerRepsWithContactEmail()) {
            var u = users.lockIdentity(StaffRole.REPRESENTATIVE, id).orElseThrow();
            releaseEmail(u);
            u.setUpdateBy(legacy.provisioningActor());
        }
        users.flush();
        if (!bootstrap.email().isEmpty()) {
            var root = provision(StaffRole.SUPER_ADMIN, "superadmin", "superadmin", bootstrap.email());
            if (!root.email().equals(bootstrap.email())) {
                root.changeEmail(bootstrap.email());
                root.setUpdateBy(legacy.provisioningActor());
            }
        }
        for (String id : legacy.unmappedShops()) shop(id);
        for (var rep : legacy.unmappedReps()) syncRepresentative((String) rep.get("id"), (String) rep.get("email"), true);
    }

    /** Changing a subordinate's credentials must not confer access the administrator cannot delegate. */
    @Override
    public void requireCredentialControl(StaffPrincipal actor, StaffRole role, String subject) {
        actor.requireManages(role);
        users
            .lockIdentity(role, subject)
            .map(AccessUser::permissions)
            .orElse(Features.ceiling(role))
            .forEach(actor::require);
    }

    @Override
    public void shop(String shopId) {
        provision(StaffRole.VENDOR, shopId, shopId, null);
    }

    private static void releaseEmail(AccessUser u) {
        if (!u.email().endsWith("@accounts.invalid")) u.changeEmail(UUID.randomUUID() + "@accounts.invalid");
    }

    @Override
    public void syncRepresentative(String employeeId, String email, boolean eligible) {
        var existing = users.lockIdentity(StaffRole.REPRESENTATIVE, employeeId);
        if (!eligible) {
            // Keep the UUID, policy and audit trail. HR owns the real address until desk access returns.
            existing.ifPresent(DirectoryServiceImpl::releaseEmail);
        } else {
            var u = existing.orElseGet(() -> provision(StaffRole.REPRESENTATIVE, employeeId, "desk." + employeeId, email));
            if (!u.email().equals(canonical(email))) u.changeEmail(canonical(email));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Detail me(StaffPrincipal actor) {
        var u=users.findById(actor.userId()).orElseThrow(DirectoryServiceImpl::missing);
        return new Detail(User.from(u),u.revision(),actor.permissions(),roles.get(u.role()).permissions());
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
            b.role().storeStaff() && b.role()!=StaffRole.SUPER_ADMIN,
            "Choose a management role. Shops and representatives use their existing onboarding."
        );
        String name = canonical(b.username()),
            subject = UUID.randomUUID().toString();
        require(
            !name.equals("superadmin") && !name.equals("manager") && !name.startsWith("desk."),
            "Reserved username."
        );
        allowed(b.role(), b.permissions());
        require(roles.get(b.role()).permissions().containsAll(b.permissions()),"Permission disabled for this role.");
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
        var assignable = new HashSet<>(roles.get(u.role()).permissions());
        assignable.retainAll(actor.permissions());
        return new Detail(User.from(u), u.revision(), u.permissions(), Set.copyOf(assignable));
    }

    @Override
    public Detail policy(StaffPrincipal actor, String id, Policy b) {
        var u = editable(actor, id);
        if (u.revision() != b.expectedRevision()) throw new ResponseStatusException(
            HttpStatus.CONFLICT, "Permissions changed since you opened this account. Review the current policy."
        );
        allowed(u.role(), b.permissions());
        var current = u.permissions();
        boolean reactivating = !u.getIsActive() && b.active();
        // Retaining or explicitly revoking is not granting. Reactivation grants effective access anew.
        var roleFeatures=roles.get(u.role()).permissions();
        for (String key : b.permissions()) if (reactivating || !current.contains(key)) {
            actor.require(key);
            require(roleFeatures.contains(key),"Permission disabled for this role.");
        }
        if (current.equals(b.permissions()) && u.getIsActive().equals(b.active())) return manageable(actor, u);
        u.setPolicy(b.permissions(), b.active());
        users.flush();
        events.publishEvent(new AccountAccessChanged(u.role(), u.subject()));
        return manageable(actor, u);
    }

    @Override
    public Detail reassign(StaffPrincipal actor, String id, RoleChange b) {
        if (actor.role() != StaffRole.SUPER_ADMIN) throw new ResponseStatusException(
            HttpStatus.FORBIDDEN,
            "Super admin only."
        );
        var u = editable(actor, id);
        var previous = u.role();
        require(
            previous.storeStaff() &&
                !u.subject().equals("manager") &&
                b.role().storeStaff() &&
                b.role() != StaffRole.SUPER_ADMIN,
            "Only named store staff can change job roles. Shop, desk and bootstrap identities are fixed."
        );
        if (u.revision() != b.expectedRevision()) throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Account changed. Reload before assigning a role."
        );
        if (previous != b.role()) {
            // A job change never implicitly grants extra features and never replaces the login identity.
            var retained = new HashSet<>(u.permissions());
            retained.retainAll(roles.get(previous).permissions());
            retained.retainAll(roles.get(b.role()).permissions());
            u.reassign(b.role(), retained);
            users.flush();
            events.publishEvent(new AccountAccessChanged(previous, u.subject()));
        }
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
