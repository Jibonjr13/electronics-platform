package com.electronics.backend.controller;

import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserSession;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;
import com.electronics.backend.security.JwtService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminUserControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserSessionRepository userSessionRepository;

    private User createUser(String... roleNames) {

        Set<Role> roles = new HashSet<>();

        for (String roleName : roleNames) {
            roles.add(
                    roleRepository.findByName(roleName)
                            .orElseThrow()
            );
        }

        User user = new User();

        user.setName("Admin API Test User");
        user.setEmail(
                "admin-api-" + UUID.randomUUID() + "@example.com"
        );
        user.setPasswordHash("test-password-hash");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(roles);

        return userRepository.saveAndFlush(user);
    }

    private UserSession createSession(User user) {

        LocalDateTime now = LocalDateTime.now();

        UserSession session = new UserSession();

        session.setUser(user);
        session.setRefreshTokenHash(
                UUID.randomUUID().toString()
        );
        session.setFamilyId(UUID.randomUUID().toString());
        session.setExpiresAt(now.plusDays(30));
        session.setAbsoluteExpiresAt(now.plusDays(90));
        session.setLastUsedAt(now);

        return userSessionRepository.saveAndFlush(session);
    }

    private String tokenFor(User user, String... claimedRoles) {

        UserSession session = createSession(user);

        return jwtService.generateAccessToken(
                user.getEmail(),
                List.of(claimedRoles),
                session.getId(),
                user.getTokenVersion()
        );
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor
            bearer(String token) {

        return request -> {
            request.addHeader(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + token
            );
            return request;
        };
    }

    @Test
    void shouldAllowAdminToListUsers() throws Exception {

        User admin = createUser("ADMIN");

        mockMvc.perform(
                get("/api/admin/users")
                        .with(bearer(tokenFor(admin, "ADMIN")))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content").isArray())
        .andExpect(jsonPath("$.content[0].email")
                .value(admin.getEmail()));
    }

    @Test
    void shouldAllowAdminToViewUserDetails() throws Exception {

        User admin = createUser("ADMIN");
        User customer = createUser("CUSTOMER");

        mockMvc.perform(
                get("/api/admin/users/{id}", customer.getId())
                        .with(bearer(tokenFor(admin, "ADMIN")))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(customer.getId()))
        .andExpect(jsonPath("$.email").value(customer.getEmail()))
        .andExpect(jsonPath("$.roles").isArray())
        .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void shouldAllowAdminToGrantTechnicianRole() throws Exception {

        User admin = createUser("ADMIN");
        User customer = createUser("CUSTOMER");

        mockMvc.perform(
                post("/api/admin/users/{id}/roles", customer.getId())
                        .with(bearer(tokenFor(admin, "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "roleName": "TECHNICIAN",
                                    "reason": "Technician appointment"
                                }
                                """)
        )
        .andExpect(status().isNoContent());

        User updated = userRepository
                .findByIdWithRoles(customer.getId())
                .orElseThrow();

        org.assertj.core.api.Assertions.assertThat(updated.getRoles())
                .extracting(Role::getName)
                .contains("CUSTOMER", "TECHNICIAN");
    }

    @Test
    void shouldRejectInvalidRoleGrantRequest() throws Exception {

        User admin = createUser("ADMIN");
        User customer = createUser("CUSTOMER");

        mockMvc.perform(
                post("/api/admin/users/{id}/roles", customer.getId())
                        .with(bearer(tokenFor(admin, "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "roleName": "CUSTOMER",
                                    "reason": "Invalid role assignment"
                                }
                                """)
        )
        .andExpect(status().isBadRequest());
    }

    @Test
    void shouldAllowAdminToRevokeRoleUsingNormalizedRoleName()
            throws Exception {

        User admin = createUser("ADMIN");
        User technician = createUser("CUSTOMER", "TECHNICIAN");

        mockMvc.perform(
                delete(
                        "/api/admin/users/{id}/roles/{roleName}",
                        technician.getId(),
                        " technician "
                )
                .param("reason", "Technician access revoked")
                .with(bearer(tokenFor(admin, "ADMIN")))
        )
        .andExpect(status().isNoContent());

        User updated = userRepository
                .findByIdWithRoles(technician.getId())
                .orElseThrow();

        org.assertj.core.api.Assertions.assertThat(updated.getRoles())
                .extracting(Role::getName)
                .containsExactly("CUSTOMER");
    }

    @Test
    void shouldAllowAdminToBlockCustomer() throws Exception {

        User admin = createUser("ADMIN");
        User customer = createUser("CUSTOMER");

        mockMvc.perform(
                patch("/api/admin/users/{id}/status", customer.getId())
                        .with(bearer(tokenFor(admin, "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "status": "BLOCKED",
                                    "reason": "Policy violation"
                                }
                                """)
        )
        .andExpect(status().isNoContent());

        User updated = userRepository.findById(customer.getId())
                .orElseThrow();

        org.assertj.core.api.Assertions.assertThat(updated.getAccountStatus())
                .isEqualTo(AccountStatus.BLOCKED);
    }

    @Test
    void shouldRejectInvalidAccountStatusRequest() throws Exception {

        User admin = createUser("ADMIN");
        User customer = createUser("CUSTOMER");

        mockMvc.perform(
                patch("/api/admin/users/{id}/status", customer.getId())
                        .with(bearer(tokenFor(admin, "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "status": null,
                                    "reason": "Invalid status"
                                }
                                """)
        )
        .andExpect(status().isBadRequest());
    }

    @Test
    void shouldAllowAdminToViewUserAuditHistory()
            throws Exception {

        User admin = createUser("ADMIN");
        User customer = createUser("CUSTOMER");

        mockMvc.perform(
                get(
                        "/api/admin/users/{id}/audit-logs",
                        customer.getId()
                )
                .with(bearer(tokenFor(admin, "ADMIN")))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldAllowAdminToViewAllAuditHistory()
            throws Exception {

        User admin = createUser("ADMIN");

        mockMvc.perform(
                get("/api/admin/user-audit-logs")
                        .with(bearer(tokenFor(admin, "ADMIN")))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldRejectInvalidAuditPagination()
            throws Exception {

        User admin = createUser("ADMIN");

        mockMvc.perform(
                get("/api/admin/user-audit-logs")
                        .param("page", "-1")
                        .with(bearer(tokenFor(admin, "ADMIN")))
        )
        .andExpect(status().isBadRequest());
    }

    @Test
    void shouldDenyCustomerAccessToAdminUserDetails()
            throws Exception {

        User customer = createUser("CUSTOMER");
        User anotherCustomer = createUser("CUSTOMER");

        mockMvc.perform(
                get("/api/admin/users/{id}", anotherCustomer.getId())
                        .with(bearer(tokenFor(customer, "ADMIN")))
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void shouldDenyTechnicianAccessToAdminUserList()
            throws Exception {

        User technician = createUser("TECHNICIAN");

        mockMvc.perform(
                get("/api/admin/users")
                        .with(bearer(tokenFor(technician, "ADMIN")))
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectUnauthenticatedAdminApiAccess()
            throws Exception {

        mockMvc.perform(
                get("/api/admin/users")
        )
        .andExpect(status().isUnauthorized());
    }
}