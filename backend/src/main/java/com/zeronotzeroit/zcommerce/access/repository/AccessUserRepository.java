package com.zeronotzeroit.zcommerce.access.repository;

import com.zeronotzeroit.zcommerce.access.model.AccessUser;
import com.zeronotzeroit.zcommerce.authentication.StaffRole;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;

public interface AccessUserRepository extends JpaRepository<AccessUser, String> {
    Optional<AccessUser> findByUsername(String username);

    @EntityGraph(attributePaths = "grants")
    Optional<AccessUser> findByRoleAndSubject(StaffRole role, String subject);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AccessUser u where u.id=:id")
    Optional<AccessUser> lockById(String id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AccessUser u where u.role=:role and u.subject=:subject")
    Optional<AccessUser> lockIdentity(StaffRole role, String subject);

    boolean existsByIdAndIsActiveTrueAndRevision(String id, int revision);

    @Query(
        "select u from AccessUser u where u.role in :roles and (lower(u.username) like lower(concat('%',:q,'%')) or lower(u.email) like lower(concat('%',:q,'%')))"
    )
    Page<AccessUser> search(java.util.Set<StaffRole> roles, String q, Pageable pageable);
}
