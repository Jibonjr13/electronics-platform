
package com.electronics.backend.service;

import com.electronics.backend.dto.AdminUserRoleChangeRequest;
import com.electronics.backend.dto.AdminUserStatusChangeRequest;
import com.electronics.backend.entity.AdminUserAuditLog;
import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserSession;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.enums.AdminUserAuditAction;
import com.electronics.backend.repository.AdminUserAuditLogRepository;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminUserManagementServiceIntegrationTest {

    @Autowired
    private AdminUserManagementService service;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserSessionRepository sessionRepository;

    @Autowired
    private AdminUserAuditLogRepository auditRepository;

    @PersistenceContext
    private EntityManager entityManager;


    private User createUser(
            String roleName,
            AccountStatus status
    ) {

        Role role = roleRepository.findByName(roleName)
                .orElseThrow();

        User user = new User();

        user.setName("Admin Management Test");
        user.setEmail(
                "admin-test-" + UUID.randomUUID() + "@example.com"
        );
        user.setPasswordHash("test-password-hash");
        user.setAccountStatus(status);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(Set.of(role)));

        return userRepository.saveAndFlush(user);
    }


    private UserSession createSession(User user) {

        UserSession session = new UserSession();

        session.setUser(user);
        session.setRefreshTokenHash(
                UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().substring(0, 4)
        );
        session.setExpiresAt(
                LocalDateTime.now().plusDays(7)
        );
        session.setFamilyId(java.util.UUID.randomUUID().toString());
        session.setAbsoluteExpiresAt(LocalDateTime.now().plusDays(90));
        session.setLastUsedAt(LocalDateTime.now());

        return sessionRepository.saveAndFlush(session);
    }


    private void clearPersistenceContext() {

        entityManager.flush();
        entityManager.clear();
    }


    @Test
    void shouldGrantTechnicianRoleAndCreateAuditLog() {

        User admin = createUser(
                "ADMIN",
                AccountStatus.ACTIVE
        );

        User customer = createUser(
                "CUSTOMER",
                AccountStatus.ACTIVE
        );

        service.grantRole(
                customer.getId(),
                new AdminUserRoleChangeRequest(
                        "TECHNICIAN",
                        "Promoted to technician"
                ),
                admin.getEmail()
        );

        clearPersistenceContext();

        User updated = userRepository
                .findByIdWithRoles(customer.getId())
                .orElseThrow();

        assertThat(updated.getRoles())
                .extracting(Role::getName)
                .contains("CUSTOMER", "TECHNICIAN");

        List<AdminUserAuditLog> logs =
                auditRepository
                        .findAllByTarget_IdOrderByCreatedAtDescIdDesc(
                                customer.getId(),
                                org.springframework.data.domain.PageRequest.of(0, 10)
                        )
                        .getContent();

        assertThat(logs).hasSize(1);

        assertThat(logs.get(0).getAction())
                .isEqualTo(AdminUserAuditAction.ROLE_GRANTED);

        assertThat(logs.get(0).getOldValue()).isNull();
        assertThat(logs.get(0).getNewValue())
                .isEqualTo("TECHNICIAN");

        assertThat(logs.get(0).getReason())
                .isEqualTo("Promoted to technician");
    }


    @Test
    void shouldRevokeTechnicianRoleAndCreateAuditLog() {

        User admin = createUser(
                "ADMIN",
                AccountStatus.ACTIVE
        );


        Role customerRole = roleRepository
                .findByName("CUSTOMER")
                .orElseThrow();

        User technician = createUser(
                "TECHNICIAN",
                AccountStatus.ACTIVE
        );

        technician.getRoles().add(customerRole);
        userRepository.saveAndFlush(technician);

        service.revokeRole(
                technician.getId(),
                "TECHNICIAN",
                "Technician access revoked",
                admin.getEmail()
        );

        clearPersistenceContext();

        User updated = userRepository
                .findByIdWithRoles(technician.getId())
                .orElseThrow();

        assertThat(updated.getRoles())
                .extracting(Role::getName)
                .containsExactly("CUSTOMER");

        List<AdminUserAuditLog> logs =
                auditRepository
                        .findAllByTarget_IdOrderByCreatedAtDescIdDesc(
                                technician.getId(),
                                org.springframework.data.domain.PageRequest.of(0, 10)
                        )
                        .getContent();

        assertThat(logs).hasSize(1);

        assertThat(logs.get(0).getAction())
                .isEqualTo(AdminUserAuditAction.ROLE_REVOKED);

        assertThat(logs.get(0).getOldValue())
                .isEqualTo("TECHNICIAN");

        assertThat(logs.get(0).getNewValue()).isNull();
    }


    @Test
    void shouldChangeAccountStatusAndCreateAuditLog() {

        User admin = createUser(
                "ADMIN",
                AccountStatus.ACTIVE
        );

        User customer = createUser(
                "CUSTOMER",
                AccountStatus.ACTIVE
        );

        service.changeAccountStatus(
                customer.getId(),
                new AdminUserStatusChangeRequest(
                        AccountStatus.BLOCKED,
                        "Policy violation"
                ),
                admin.getEmail()
        );

        clearPersistenceContext();

        User updated = userRepository.findById(customer.getId())
                .orElseThrow();

        assertThat(updated.getAccountStatus())
                .isEqualTo(AccountStatus.BLOCKED);

        List<AdminUserAuditLog> logs =
                auditRepository
                        .findAllByTarget_IdOrderByCreatedAtDescIdDesc(
                                customer.getId(),
                                org.springframework.data.domain.PageRequest.of(0, 10)
                        )
                        .getContent();

        assertThat(logs).hasSize(1);

        assertThat(logs.get(0).getAction())
                .isEqualTo(AdminUserAuditAction.ACCOUNT_STATUS_CHANGED);

        assertThat(logs.get(0).getOldValue())
                .isEqualTo("ACTIVE");

        assertThat(logs.get(0).getNewValue())
                .isEqualTo("BLOCKED");
    }


    @Test
    void shouldRevokeAllActiveSessionsAfterRoleChange() {

        User admin = createUser(
                "ADMIN",
                AccountStatus.ACTIVE
        );

        User customer = createUser(
                "CUSTOMER",
                AccountStatus.ACTIVE
        );

        createSession(customer);
        createSession(customer);

        service.grantRole(
                customer.getId(),
                new AdminUserRoleChangeRequest(
                        "TECHNICIAN",
                        "Role assignment"
                ),
                admin.getEmail()
        );

        clearPersistenceContext();

        List<UserSession> sessions = sessionRepository.findAll()
                .stream()
                .filter(session ->
                        session.getUser().getId().equals(customer.getId())
                )
                .toList();

        assertThat(sessions).hasSize(2);

        assertThat(sessions)
                .allMatch(session -> session.getRevokedAt() != null);
    }


    @Test
    void shouldRevokeAllActiveSessionsAfterStatusChange() {

        User admin = createUser(
                "ADMIN",
                AccountStatus.ACTIVE
        );

        User customer = createUser(
                "CUSTOMER",
                AccountStatus.ACTIVE
        );

        createSession(customer);
        createSession(customer);

        service.changeAccountStatus(
                customer.getId(),
                new AdminUserStatusChangeRequest(
                        AccountStatus.DISABLED,
                        "Account disabled"
                ),
                admin.getEmail()
        );

        clearPersistenceContext();

        List<UserSession> sessions = sessionRepository.findAll()
                .stream()
                .filter(session ->
                        session.getUser().getId().equals(customer.getId())
                )
                .toList();

        assertThat(sessions).hasSize(2);

        assertThat(sessions)
                .allMatch(session -> session.getRevokedAt() != null);
    }


    @Test
    void shouldPreventAdminFromChangingOwnRole() {

        User admin = createUser(
                "ADMIN",
                AccountStatus.ACTIVE
        );

        assertThatThrownBy(() ->
                service.revokeRole(
                        admin.getId(),
                        "ADMIN",
                        "Self demotion attempt",
                        admin.getEmail()
                )
        )
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("cannot modify their own account");
    }


    @Test
    void shouldPreventAdminFromChangingOwnAccountStatus() {

        User admin = createUser(
                "ADMIN",
                AccountStatus.ACTIVE
        );

        assertThatThrownBy(() ->
                service.changeAccountStatus(
                        admin.getId(),
                        new AdminUserStatusChangeRequest(
                                AccountStatus.DISABLED,
                                "Self disable attempt"
                        ),
                        admin.getEmail()
                )
        )
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("cannot modify their own account");
    }


    @Test
    void shouldNotActivateAccountWithUnverifiedEmail() {

        User admin = createUser(
                "ADMIN",
                AccountStatus.ACTIVE
        );

        User customer = createUser(
                "CUSTOMER",
                AccountStatus.DISABLED
        );

        customer.setEmailVerifiedAt(null);
        userRepository.saveAndFlush(customer);

        assertThatThrownBy(() ->
                service.changeAccountStatus(
                        customer.getId(),
                        new AdminUserStatusChangeRequest(
                                AccountStatus.ACTIVE,
                                "Activation attempt"
                        ),
                        admin.getEmail()
                )
        )
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("verified email");
    }


    @Test
    void shouldNotAllowManualPendingVerificationStatus() {

        User admin = createUser(
                "ADMIN",
                AccountStatus.ACTIVE
        );

        User customer = createUser(
                "CUSTOMER",
                AccountStatus.ACTIVE
        );

        assertThatThrownBy(() ->
                service.changeAccountStatus(
                        customer.getId(),
                        new AdminUserStatusChangeRequest(
                                AccountStatus.PENDING_VERIFICATION,
                                "Invalid status transition"
                        ),
                        admin.getEmail()
                )
        )
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("PENDING_VERIFICATION");
    }
}
