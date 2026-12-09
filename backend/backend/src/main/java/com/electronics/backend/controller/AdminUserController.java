
package com.electronics.backend.controller;

import com.electronics.backend.dto.AdminUserAuditLogResponse;
import com.electronics.backend.dto.AdminUserResponse;
import com.electronics.backend.dto.AdminUserRoleChangeRequest;
import com.electronics.backend.dto.AdminUserStatusChangeRequest;

import com.electronics.backend.enums.AccountStatus;

import com.electronics.backend.service.AdminUserManagementService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private static final int MAX_PAGE_SIZE = 100;

    private static final Set<String> MANAGEABLE_ROLES =
            Set.of("ADMIN", "TECHNICIAN");

    private static final Sort DEFAULT_SORT = Sort.by(
            Sort.Order.desc("createdAt"),
            Sort.Order.desc("id")
    );

    private final AdminUserManagementService adminUserManagementService;


    // =========================================================
    // GET ALL USERS
    // =========================================================

    @GetMapping("/users")
    public ResponseEntity<Page<AdminUserResponse>> getUsers(

            @RequestParam(required = false)
            String keyword,

            @RequestParam(required = false)
            AccountStatus status,

            @RequestParam(required = false)
            String role,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size

    ) {

        Pageable pageable = createPageable(page, size);

        return ResponseEntity.ok(
                adminUserManagementService.getUsers(
                        keyword,
                        status,
                        role,
                        pageable
                )
        );
    }


    // =========================================================
    // GET USER DETAILS
    // =========================================================

    @GetMapping("/users/{id}")
    public ResponseEntity<AdminUserResponse> getUserDetails(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                adminUserManagementService.getUserDetails(id)
        );
    }


    // =========================================================
    // GRANT ROLE
    // =========================================================

    @PostMapping("/users/{id}/roles")
    public ResponseEntity<Void> grantRole(

            @PathVariable Long id,

            @Valid
            @RequestBody AdminUserRoleChangeRequest request,

            @AuthenticationPrincipal Jwt jwt

    ) {

        adminUserManagementService.grantRole(
                id,
                request,
                jwt.getSubject()
        );

        return ResponseEntity.noContent().build();
    }


    // =========================================================
    // REVOKE ROLE
    // =========================================================

    @DeleteMapping("/users/{id}/roles/{roleName}")
    public ResponseEntity<Void> revokeRole(

            @PathVariable Long id,

            @PathVariable String roleName,

            @RequestParam String reason,

            @AuthenticationPrincipal Jwt jwt

    ) {

        String normalizedRole = normalizeRoleName(roleName);

        adminUserManagementService.revokeRole(
                id,
                normalizedRole,
                reason,
                jwt.getSubject()
        );

        return ResponseEntity.noContent().build();
    }


    // =========================================================
    // CHANGE ACCOUNT STATUS
    // =========================================================

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<Void> changeAccountStatus(

            @PathVariable Long id,

            @Valid
            @RequestBody AdminUserStatusChangeRequest request,

            @AuthenticationPrincipal Jwt jwt

    ) {

        adminUserManagementService.changeAccountStatus(
                id,
                request,
                jwt.getSubject()
        );

        return ResponseEntity.noContent().build();
    }


    // =========================================================
    // GET USER AUDIT HISTORY
    // =========================================================

    @GetMapping("/users/{id}/audit-logs")
    public ResponseEntity<Page<AdminUserAuditLogResponse>> getUserAuditLogs(

            @PathVariable Long id,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size

    ) {

        Pageable pageable = createPageable(page, size);

        return ResponseEntity.ok(
                adminUserManagementService.getUserAuditLogs(
                        id,
                        pageable
                )
        );
    }


    // =========================================================
    // GET ALL AUDIT HISTORY
    // =========================================================

    @GetMapping("/user-audit-logs")
    public ResponseEntity<Page<AdminUserAuditLogResponse>> getAllAuditLogs(

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size

    ) {

        Pageable pageable = createPageable(page, size);

        return ResponseEntity.ok(
                adminUserManagementService.getAllAuditLogs(pageable)
        );
    }


    // =========================================================
    // ROLE NORMALIZATION
    // =========================================================

    private String normalizeRoleName(String roleName) {

        if (roleName == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Role name is required"
            );
        }

        String normalizedRole = roleName
                .trim()
                .toUpperCase(Locale.ROOT);

        if (!MANAGEABLE_ROLES.contains(normalizedRole)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only ADMIN and TECHNICIAN roles can be revoked"
            );
        }

        return normalizedRole;
    }


    // =========================================================
    // PAGINATION
    // =========================================================

    private Pageable createPageable(int page, int size) {

        if (page < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page cannot be negative"
            );
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page size must be between 1 and 100"
            );
        }

        return PageRequest.of(page, size, DEFAULT_SORT);
    }
}
