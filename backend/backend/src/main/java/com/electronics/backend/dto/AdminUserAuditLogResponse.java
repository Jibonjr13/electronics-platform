
package com.electronics.backend.dto;

import com.electronics.backend.enums.AdminUserAuditAction;

import java.time.LocalDateTime;

public record AdminUserAuditLogResponse(

    Long id,

    Long actorUserId,
    String actorName,
    String actorEmail,

    Long targetUserId,
    String targetName,
    String targetEmail,

    AdminUserAuditAction action,

    String oldValue,
    String newValue,

    String reason,

    LocalDateTime createdAt

) {
}
