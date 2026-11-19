package com.fruitpop.market.repository;

import static com.fruitpop.market.utility.Inputs.val;

import com.fruitpop.market.authentication.StaffRole;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class StaffAccountRepository {
    public record Account(String id, String name, String passwordHash) {
        @Override public String toString() { return "Account[id=" + id + "]"; }
    }

    private final MarketRepository db;
    public StaffAccountRepository(MarketRepository db) { this.db = db; }

    public Optional<Account> vendor(String id) {
        return account("SELECT id,name,password_hash FROM shops WHERE id=? AND active=true", id);
    }

    public Optional<Account> representativeByEmail(String email) {
        return account("SELECT id,name,password_hash FROM employees WHERE email=? AND active=true AND support_agent=true", email);
    }

    public Optional<Account> representative(String id) {
        return account("SELECT id,name,password_hash FROM employees WHERE id=? AND active=true AND support_agent=true", id);
    }

    private Optional<Account> account(String query, String value) {
        return db.rows(query, value).stream().findFirst().map(row ->
            new Account(val(row, "id"), val(row, "name"), val(row, "passwordHash")));
    }

    /** Stable numeric audit ID for existing string shop/employee IDs; concurrent logins share one row. */
    @Transactional
    public int auditId(StaffRole role, String subject) {
        String lookup = "SELECT actor_id FROM audit_actors WHERE role_name=? AND subject_id=?";
        var existing = db.rows(lookup, role.name(), subject);
        if (!existing.isEmpty()) return (int) existing.get(0).get("actorId");
        db.write("INSERT INTO audit_actors(role_name,subject_id) VALUES(?,?) ON DUPLICATE KEY UPDATE subject_id=subject_id", role.name(), subject);
        return db.count(lookup + " FOR UPDATE", role.name(), subject);
    }
}
