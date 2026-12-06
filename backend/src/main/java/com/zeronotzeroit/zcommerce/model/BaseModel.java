package com.zeronotzeroit.zcommerce.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import lombok.Data;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** New audited aggregates inherit these columns. Legacy business IDs and foreign keys remain intact. */
@Data
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseModel {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 36, nullable = false, updatable = false)
    private String id;

    @CreatedBy
    @Column(name = "created_by", nullable = false, updatable = false)
    private Integer createdBy;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Unlike createdBy, the last modifier must remain writable on UPDATE.
    @LastModifiedBy
    @Column(name = "update_by", nullable = false)
    private Integer updateBy;

    @LastModifiedDate
    @Column(name = "update_at", nullable = false)
    private LocalDateTime updateAt;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive;

    @PrePersist
    protected void setPreInsertData() {
        if (createdAt == null) createdAt = LocalDateTime.now(ZoneOffset.UTC);
        isActive = true;
    }

    @PreUpdate
    protected void setPreUpdateData() {
        updateAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    // Post callbacks run after the SQL, but still inside the transaction. Verify the audit
    // invariant here; assigning a last-modified timestamp here would be too late to persist it.
    @PostPersist @PostUpdate
    protected void verifyWrittenAudit() {
        if (createdBy == null || updateBy == null || updateAt == null || updateAt.isBefore(createdAt)) {
            throw new IllegalStateException("An audited write requires an actor and an ordered UTC timestamp.");
        }
    }
}
