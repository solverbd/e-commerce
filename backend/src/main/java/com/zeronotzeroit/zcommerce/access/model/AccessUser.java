package com.zeronotzeroit.zcommerce.access.model;

import com.zeronotzeroit.zcommerce.authentication.StaffRole;
import com.zeronotzeroit.zcommerce.model.BaseModel;
import jakarta.persistence.*;
import java.util.*;

/** Login identity, separate from an order's customer, shop or HR record. Never serialize this entity. */
@Entity
@Table(name = "access_users", uniqueConstraints = @UniqueConstraint(columnNames = { "role_name", "subject_id" }))
public class AccessUser extends BaseModel {

    @Column(name = "user_code", length = 40, nullable = false, unique = true, updatable = false)
    private String userCode;

    @Column(length = 80, nullable = false, unique = true, updatable = false)
    private String username;

    @Column(length = 120, nullable = false, unique = true)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "role_name", length = 24, nullable = false)
    private StaffRole role;

    @Column(name = "subject_id", length = 42, nullable = false, updatable = false)
    private String subject;

    @Column(name = "password_hash")
    private String passwordHash;

    @Column(nullable = false)
    private int revision;

    @ElementCollection
    @CollectionTable(name = "access_grants", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "feature_key", nullable = false, length = 32)
    private Set<String> grants = new HashSet<>();

    protected AccessUser() {}

    public AccessUser(
        String username,
        String email,
        StaffRole role,
        String subject,
        String passwordHash,
        Set<String> grants
    ) {
        this.userCode = "U-" + UUID.randomUUID();
        this.username = username;
        this.email = email;
        this.role = role;
        this.subject = subject;
        this.passwordHash = passwordHash;
        this.grants.addAll(grants);
    }

    public String code() {
        return userCode;
    }

    public String username() {
        return username;
    }

    public String email() {
        return email;
    }

    public String subject() {
        return subject;
    }

    public StaffRole role() {
        return role;
    }

    public String credential() {
        return passwordHash;
    }

    public int revision() {
        return revision;
    }

    public Set<String> permissions() {
        return Set.copyOf(grants);
    }

    public void setPolicy(Set<String> permissions, boolean active) {
        grants.clear();
        grants.addAll(permissions);
        setIsActive(active);
        revision++;
    }

    public void reassign(StaffRole role, Set<String> retained) {
        this.role = role;
        setPolicy(retained, getIsActive());
    }

    public void changeEmail(String value) {
        email = value;
    }

    @Override
    public String toString() {
        return "AccessUser[id=" + getId() + "]";
    }
}
