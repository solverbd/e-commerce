package com.zeronotzeroit.zcommerce.catalog.repository;

import static org.junit.jupiter.api.Assertions.*;

import com.zeronotzeroit.zcommerce.authentication.*;
import com.zeronotzeroit.zcommerce.catalog.model.InventoryEdit;
import com.zeronotzeroit.zcommerce.config.AuditConfiguration;
import com.zeronotzeroit.zcommerce.testing.MysqlFixture;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@Tag("mysql-fixture")
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(AuditConfiguration.class)
class InventoryEditRepositoryTest {
    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry registry) {
        var fixture = MysqlFixture.verified();
        registry.add("spring.datasource.url", fixture::url);
        registry.add("spring.datasource.username", () -> MysqlFixture.USER);
        registry.add("spring.datasource.password", fixture::password);
    }

    @Autowired JdbcTemplate sql;
    @Autowired InventoryEditRepository edits;
    @Autowired EntityManager em;
    @AfterEach void clearIdentity() { SecurityContextHolder.clearContext(); }

    @Test void jpaAuditUsesTheVerifiedIdentityWithoutDependingOnAnHttpRequest() {
        sql.update("INSERT INTO shops(id,name,location,bio,color) VALUES('a','Shop','Here','Test shop','#ffffff')");
        sql.update("""
            INSERT INTO fruits(id,vendor_id,name,category,price,unit,stock,badge,photo,color,description,position_no)
            VALUES('p','a','Fruit','Citrus',1,'kg',1,'','mango','#ffffff','Fixture',1)
            """);
        sql.update("INSERT INTO audit_actors(role_name,subject_id) VALUES('MANAGER','slice-manager'),('VENDOR','slice-vendor')");
        int manager = sql.queryForObject("SELECT actor_id FROM audit_actors WHERE subject_id='slice-manager'", Integer.class);
        int vendor = sql.queryForObject("SELECT actor_id FROM audit_actors WHERE subject_id='slice-vendor'", Integer.class);
        authenticate(StaffRole.MANAGER, "slice-manager", manager);
        var edit = new InventoryEdit("p");
        edit.recordEdit();
        edits.saveAndFlush(edit);
        authenticate(StaffRole.VENDOR, "slice-vendor", vendor);
        edit.recordEdit();
        edits.flush();
        em.clear();
        var stored = edits.findByProductId("p").orElseThrow();
        assertEquals(manager, stored.getCreatedBy());
        assertEquals(vendor, stored.getUpdateBy());
        assertEquals(2, stored.getRevision());
    }

    private void authenticate(StaffRole role, String subject, int actor) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            new StaffPrincipal(role, subject, actor, "fixture", "test-only", 0, com.zeronotzeroit.zcommerce.access.model.Features.ceiling(role)), null, List.of()));
    }
}
