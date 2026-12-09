package com.electronics.backend.repository;

import com.electronics.backend.entity.AdminUserAuditLog;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminUserAuditLogRepository
        extends JpaRepository<AdminUserAuditLog, Long> {

    @EntityGraph(attributePaths = {"actor", "target"})
    Page<AdminUserAuditLog>
    findAllByTarget_IdOrderByCreatedAtDescIdDesc(
            Long targetUserId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"actor", "target"})
    Page<AdminUserAuditLog>
    findAllByActor_IdOrderByCreatedAtDescIdDesc(
            Long actorUserId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"actor", "target"})
    Page<AdminUserAuditLog>
    findAllByOrderByCreatedAtDescIdDesc(
            Pageable pageable
    );
}