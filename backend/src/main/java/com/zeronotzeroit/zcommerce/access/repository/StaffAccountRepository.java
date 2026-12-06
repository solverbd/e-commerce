package com.zeronotzeroit.zcommerce.access.repository;

import static com.zeronotzeroit.zcommerce.utility.Inputs.val;

import com.zeronotzeroit.zcommerce.authentication.StaffRole;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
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
        return account("SELECT id,name,password_hash FROM shops WHERE id=? AND active=true AND EXISTS (SELECT 1 FROM market_policy WHERE id=1 AND vendor_mode='Multi')", id);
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
        return actorId(role.name(),subject);
    }
    @Transactional public int provisioningActor() { return actorId("SYSTEM", "identity-migration"); }
    public java.util.List<String> unmappedShops() {
        return db.rows("SELECT s.id FROM shops s WHERE NOT EXISTS (SELECT 1 FROM access_users u WHERE u.role_name='VENDOR' AND u.subject_id=s.id)")
            .stream().map(row -> (String)row.get("id")).toList();
    }
    public java.util.List<String> formerRepsWithContactEmail() {
        return db.rows("""
            SELECT e.id FROM employees e JOIN access_users u ON u.subject_id=e.id AND u.role_name='REPRESENTATIVE'
            WHERE e.support_agent=false AND u.email NOT LIKE '%@accounts.invalid'
            """).stream().map(row -> (String) row.get("id")).toList();
    }
    public void clearDormantDeskCredentials() {
        db.write("UPDATE employees SET password_hash=NULL WHERE support_agent=false AND password_hash IS NOT NULL");
    }
    public java.util.List<java.util.Map<String,Object>> unmappedReps() {
        return db.rows("SELECT e.id,e.email FROM employees e WHERE e.support_agent=true AND NOT EXISTS (SELECT 1 FROM access_users u WHERE u.role_name='REPRESENTATIVE' AND u.subject_id=e.id)");
    }
    private int actorId(String roleName,String subject) {
        String lookup = "SELECT actor_id FROM audit_actors WHERE role_name=? AND subject_id=?";
        var existing = db.rows(lookup, roleName, subject);
        if (!existing.isEmpty()) return (int) existing.get(0).get("actorId");
        db.write("INSERT INTO audit_actors(role_name,subject_id) VALUES(?,?) ON DUPLICATE KEY UPDATE subject_id=subject_id", roleName, subject);
        return db.count(lookup + " FOR UPDATE", roleName, subject);
    }
}
