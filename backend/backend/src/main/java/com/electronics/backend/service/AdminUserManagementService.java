package com.electronics.backend.service;

import com.electronics.backend.dto.AdminUserAuditLogResponse;
import com.electronics.backend.dto.AdminUserResponse;
import com.electronics.backend.dto.AdminUserRoleChangeRequest;
import com.electronics.backend.dto.AdminUserStatusChangeRequest;

import com.electronics.backend.entity.AdminUserAuditLog;
import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;

import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.enums.AdminUserAuditAction;

import com.electronics.backend.repository.AdminUserAuditLogRepository;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AdminUserManagementService {

    private static final String ADMIN_ROLE = "ADMIN";
    private static final String TECHNICIAN_ROLE = "TECHNICIAN";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserSessionRepository userSessionRepository;
    private final AdminUserAuditLogRepository auditLogRepository;


    // =========================================================
    // USER LIST
    // =========================================================

    @Transactional(readOnly = true)
    public Page<AdminUserResponse> getUsers(
            String keyword,
            AccountStatus status,
            String roleName,
            Pageable pageable
    ) {

        String normalizedKeyword = normalizeKeyword(keyword);
        String normalizedRole = normalizeRoleFilter(roleName);

        Page<User> users = userRepository.searchAdminUsers(
                normalizedKeyword,
                status,
                normalizedRole,
                pageable
        );

        List<Long> userIds = users.getContent()
                .stream()
                .map(User::getId)
                .toList();

        if (!userIds.isEmpty()) {
            userRepository.findAllWithRolesByIdIn(userIds);
        }

        return users.map(this::toResponse);
    }


    // =========================================================
    // USER DETAILS
    // =========================================================

    @Transactional(readOnly = true)
    public AdminUserResponse getUserDetails(Long userId) {

        User user = userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> notFound("User not found"));

        return toResponse(user);
    }


    // =========================================================
    // GRANT ROLE
    // =========================================================

    @Transactional
    public void grantRole(
            Long targetUserId,
            AdminUserRoleChangeRequest request,
            String actorEmail
    ) {

        lockAdminRole();

        User actor = findActiveAdmin(actorEmail);
        User target = findTargetForUpdate(targetUserId);

        preventSelfModification(actor, target);

        String roleName = normalizeAssignableRole(request.roleName());
        String reason = normalizeReason(request.reason());

        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> notFound(
                        "Role not found: " + roleName
                ));

        boolean alreadyAssigned = target.getRoles()
                .stream()
                .anyMatch(existing ->
                        existing.getName().equals(roleName)
                );

        if (alreadyAssigned) {
            return;
        }

        validateRoleAssignmentTarget(target);

        target.getRoles().add(role);

        auditLogRepository.save(
                new AdminUserAuditLog(
                        actor,
                        target,
                        AdminUserAuditAction.ROLE_GRANTED,
                        null,
                        roleName,
                        reason
                )
        );

        revokeAllSessions(target);
    }


    // =========================================================
    // REVOKE ROLE
    // =========================================================

    @Transactional
    public void revokeRole(
            Long targetUserId,
            String requestedRoleName,
            String requestedReason,
            String actorEmail
    ) {

        lockAdminRole();

        User actor = findActiveAdmin(actorEmail);
        User target = findTargetForUpdate(targetUserId);

        preventSelfModification(actor, target);

        String roleName = normalizeAssignableRole(
                requestedRoleName
        );

        String reason = normalizeReason(requestedReason);

        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> notFound(
                        "Role not found: " + roleName
                ));

        boolean assigned = target.getRoles()
                .stream()
                .anyMatch(existing ->
                        existing.getName().equals(roleName)
                );

        if (!assigned) {
            return;
        }

        if (ADMIN_ROLE.equals(roleName)
                && target.getAccountStatus() == AccountStatus.ACTIVE) {

            long activeAdmins = userRepository
                    .countUsersByRoleNameAndStatus(
                            ADMIN_ROLE,
                            AccountStatus.ACTIVE
                    );

            if (activeAdmins <= 1) {
                throw conflict(
                        "The last active administrator cannot be demoted"
                );
            }
        }

        target.getRoles().remove(role);

        auditLogRepository.save(
                new AdminUserAuditLog(
                        actor,
                        target,
                        AdminUserAuditAction.ROLE_REVOKED,
                        roleName,
                        null,
                        reason
                )
        );

        revokeAllSessions(target);
    }


    // =========================================================
    // ACCOUNT STATUS CHANGE
    // =========================================================

    @Transactional
    public void changeAccountStatus(
            Long targetUserId,
            AdminUserStatusChangeRequest request,
            String actorEmail
    ) {

        lockAdminRole();

        User actor = findActiveAdmin(actorEmail);
        User target = findTargetForUpdate(targetUserId);

        preventSelfModification(actor, target);

        AccountStatus newStatus = request.status();
        String reason = normalizeReason(request.reason());

        AccountStatus previousStatus = target.getAccountStatus();

        if (newStatus == null) {
            throw badRequest("Account status is required");
        }

        if (newStatus == AccountStatus.PENDING_VERIFICATION) {
            throw badRequest(
                    "Account cannot be manually moved to PENDING_VERIFICATION"
            );
        }

        if (previousStatus == newStatus) {
            return;
        }

        if (newStatus == AccountStatus.ACTIVE
                && target.getEmailVerifiedAt() == null) {

            throw conflict(
                    "An account must have a verified email before activation"
            );
        }

        if (previousStatus == AccountStatus.ACTIVE
                && newStatus != AccountStatus.ACTIVE
                && hasRole(target, ADMIN_ROLE)) {

            long activeAdmins = userRepository
                    .countUsersByRoleNameAndStatus(
                            ADMIN_ROLE,
                            AccountStatus.ACTIVE
                    );

            if (activeAdmins <= 1) {
                throw conflict(
                        "The last active administrator cannot be disabled or blocked"
                );
            }
        }

        target.setAccountStatus(newStatus);

        auditLogRepository.save(
                new AdminUserAuditLog(
                        actor,
                        target,
                        AdminUserAuditAction.ACCOUNT_STATUS_CHANGED,
                        previousStatus.name(),
                        newStatus.name(),
                        reason
                )
        );

        revokeAllSessions(target);
    }


    // =========================================================
    // AUDIT HISTORY
    // =========================================================

    @Transactional(readOnly = true)
    public Page<AdminUserAuditLogResponse> getUserAuditLogs(
            Long userId,
            Pageable pageable
    ) {

        if (!userRepository.existsById(userId)) {
            throw notFound("User not found");
        }

        return auditLogRepository
                .findAllByTarget_IdOrderByCreatedAtDescIdDesc(
                        userId,
                        pageable
                )
                .map(this::toAuditResponse);
    }


    @Transactional(readOnly = true)
    public Page<AdminUserAuditLogResponse> getAllAuditLogs(
            Pageable pageable
    ) {

        return auditLogRepository
                .findAllByOrderByCreatedAtDescIdDesc(pageable)
                .map(this::toAuditResponse);
    }


    // =========================================================
    // LOCKING
    // =========================================================

    private void lockAdminRole() {

        roleRepository.findByNameForUpdate(ADMIN_ROLE)
                .orElseThrow(() -> new IllegalStateException(
                        "ADMIN role is missing from the database"
                ));
    }


    private User findActiveAdmin(String email) {

        User actor = userRepository.findByEmail(email)
                .orElseThrow(() -> notFound("Admin user not found"));

        if (actor.getAccountStatus() != AccountStatus.ACTIVE
                || !hasRole(actor, ADMIN_ROLE)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Administrator permission required"
            );
        }

        return actor;
    }


    private User findTargetForUpdate(Long userId) {

        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> notFound("Target user not found"));
    }


    // =========================================================
    // VALIDATION
    // =========================================================

    private void preventSelfModification(User actor, User target) {

        if (Objects.equals(actor.getId(), target.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Administrators cannot modify their own account through this operation"
            );
        }
    }


    private void validateRoleAssignmentTarget(User target) {

        if (target.getAccountStatus() != AccountStatus.ACTIVE) {
            throw conflict(
                    "Roles can only be assigned to active accounts"
            );
        }

        if (target.getEmailVerifiedAt() == null) {
            throw conflict(
                    "Target account must have a verified email"
            );
        }
    }


    private String normalizeAssignableRole(String roleName) {

        if (roleName == null) {
            throw badRequest("Role name is required");
        }

        String normalized = roleName.trim().toUpperCase();

        if (!ADMIN_ROLE.equals(normalized)
                && !TECHNICIAN_ROLE.equals(normalized)) {

            throw badRequest(
                    "Only ADMIN and TECHNICIAN roles can be managed"
            );
        }

        return normalized;
    }


    private String normalizeRoleFilter(String roleName) {

        if (roleName == null || roleName.isBlank()) {
            return null;
        }

        String normalized = roleName.trim().toUpperCase();

        if (!List.of(
                "CUSTOMER",
                "ADMIN",
                "TECHNICIAN"
        ).contains(normalized)) {

            throw badRequest("Invalid role filter");
        }

        return normalized;
    }


    private String normalizeKeyword(String keyword) {

        if (keyword == null || keyword.isBlank()) {
            return null;
        }

        String normalized = keyword.trim();

        if (normalized.length() > 100) {
            throw badRequest(
                    "Search keyword cannot exceed 100 characters"
            );
        }

        return normalized;
    }


    private String normalizeReason(String reason) {

        if (reason == null || reason.isBlank()) {
            throw badRequest("A reason is required");
        }

        String normalized = reason.trim();

        if (normalized.length() > 500) {
            throw badRequest(
                    "Reason cannot exceed 500 characters"
            );
        }

        return normalized;
    }


    private boolean hasRole(User user, String roleName) {

        return user.getRoles()
                .stream()
                .anyMatch(role ->
                        role.getName().equals(roleName)
                );
    }


    // =========================================================
    // SESSION REVOCATION AND TOKEN INVALIDATION
    // =========================================================

    private void revokeAllSessions(User target) {

        int currentVersion = target.getTokenVersion() == null
                ? 0
                : target.getTokenVersion();

        if (currentVersion == Integer.MAX_VALUE) {
            throw new IllegalStateException(
                    "User token version limit reached"
            );
        }

        target.setTokenVersion(currentVersion + 1);

        userSessionRepository.revokeAllActiveSessionsByUserId(
                target.getId(),
                LocalDateTime.now()
        );
    }


    // =========================================================
    // RESPONSE MAPPING
    // =========================================================

    private AdminUserResponse toResponse(User user) {

        List<String> roles = user.getRoles()
                .stream()
                .map(Role::getName)
                .sorted()
                .toList();

        return new AdminUserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getAccountStatus(),
                roles,
                user.getEmailVerifiedAt(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }


    private AdminUserAuditLogResponse toAuditResponse(
            AdminUserAuditLog log
    ) {

        User actor = log.getActor();
        User target = log.getTarget();

        return new AdminUserAuditLogResponse(
                log.getId(),

                actor.getId(),
                actor.getName(),
                actor.getEmail(),

                target.getId(),
                target.getName(),
                target.getEmail(),

                log.getAction(),

                log.getOldValue(),
                log.getNewValue(),

                log.getReason(),

                log.getCreatedAt()
        );
    }


    // =========================================================
    // EXCEPTION HELPERS
    // =========================================================

    private ResponseStatusException notFound(String message) {

        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                message
        );
    }


    private ResponseStatusException conflict(String message) {

        return new ResponseStatusException(
                HttpStatus.CONFLICT,
                message
        );
    }


    private ResponseStatusException badRequest(String message) {

        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                message
        );
    }
}