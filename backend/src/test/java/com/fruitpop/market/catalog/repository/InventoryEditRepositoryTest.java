package com.fruitpop.market.catalog.repository;

import static org.junit.jupiter.api.Assertions.*;

import com.fruitpop.market.authentication.*;
import com.fruitpop.market.catalog.model.InventoryEdit;
import com.fruitpop.market.config.AuditConfiguration;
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

@DataJpaTest(showSql = false, properties = {
    "spring.datasource.url=jdbc:h2:mem:audit_slice;MODE=MySQL;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=UNIT",
    "spring.datasource.username=sa", "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=none"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(AuditConfiguration.class)
class InventoryEditRepositoryTest {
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
        sql.update("INSERT INTO audit_actors(actor_id,role_name,subject_id) VALUES(1,'MANAGER','manager'),(2,'VENDOR','a')");
        authenticate(StaffRole.MANAGER, "manager", 1);
        var edit = new InventoryEdit("p");
        edit.recordEdit();
        edits.saveAndFlush(edit);
        authenticate(StaffRole.VENDOR, "a", 2);
        edit.recordEdit();
        edits.flush();
        em.clear();
        var stored = edits.findByProductId("p").orElseThrow();
        assertEquals(1, stored.getCreatedBy());
        assertEquals(2, stored.getUpdateBy());
        assertEquals(2, stored.getRevision());
    }

    private void authenticate(StaffRole role, String subject, int actor) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            new StaffPrincipal(role, subject, actor, "fixture", "test-only", 0, com.fruitpop.market.access.model.Features.ceiling(role)), null, List.of()));
    }
}
