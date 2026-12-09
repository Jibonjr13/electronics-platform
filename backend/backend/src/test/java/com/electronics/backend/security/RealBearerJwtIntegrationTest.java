package com.electronics.backend.security;

import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserSession;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RealBearerJwtIntegrationTest {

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

    @PersistenceContext
    private EntityManager entityManager;

    private User createUser(
            String roleName,
            AccountStatus status
    ) {

        Role role = roleRepository.findByName(roleName)
                .orElseThrow();

        User user = new User();

        user.setName("Bearer Test User");
        user.setEmail(
                "bearer-test-" + UUID.randomUUID() + "@example.com"
        );
        user.setPasswordHash("test-password-hash");
        user.setAccountStatus(status);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(Set.of(role)));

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

    private String createAccessToken(
            User user,
            String... claimedRoles
    ) {

        UserSession session = createSession(user);

        return jwtService.generateAccessToken(
                user.getEmail(),
                List.of(claimedRoles),
                session.getId(),
                user.getTokenVersion()
        );
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor
            bearerToken(String token) {

        return request -> {
            request.addHeader(
                    "Authorization",
                    "Bearer " + token
            );
            return request;
        };
    }

    @Test
    void shouldNotGrantAdminAccessFromJwtClaimAlone()
            throws Exception {

        User customer = createUser(
                "CUSTOMER",
                AccountStatus.ACTIVE
        );

        User anotherCustomer = createUser(
                "CUSTOMER",
                AccountStatus.ACTIVE
        );

        String token = createAccessToken(
                customer,
                "ADMIN"
        );

        mockMvc.perform(
                get("/api/users/{id}", anotherCustomer.getId())
                        .with(bearerToken(token))
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void shouldUseUpdatedDatabaseRoleWithExistingJwt()
            throws Exception {

        User customer = createUser(
                "CUSTOMER",
                AccountStatus.ACTIVE
        );

        User anotherCustomer = createUser(
                "CUSTOMER",
                AccountStatus.ACTIVE
        );

        String token = createAccessToken(
                customer,
                "CUSTOMER"
        );

        Long targetUserId = anotherCustomer.getId();

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        customer.setRoles(new HashSet<>(Set.of(adminRole)));

        userRepository.saveAndFlush(customer);

        entityManager.clear();

        mockMvc.perform(
                get("/api/users/{id}", targetUserId)
                        .with(bearerToken(token))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(targetUserId));
    }

    @Test
    void shouldRejectBlockedUserBearerToken()
            throws Exception {

        User user = createUser(
                "CUSTOMER",
                AccountStatus.BLOCKED
        );

        String token = createAccessToken(
                user,
                "CUSTOMER"
        );

        mockMvc.perform(
                get("/api/users/me")
                        .with(bearerToken(token))
        )
        .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectDisabledUserBearerToken()
            throws Exception {

        User user = createUser(
                "CUSTOMER",
                AccountStatus.DISABLED
        );

        String token = createAccessToken(
                user,
                "CUSTOMER"
        );

        mockMvc.perform(
                get("/api/users/me")
                        .with(bearerToken(token))
        )
        .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectBearerTokenForNonexistentUser()
            throws Exception {

        User existingUser = createUser(
                "CUSTOMER",
                AccountStatus.ACTIVE
        );

        UserSession session = createSession(existingUser);

        String token = jwtService.generateAccessToken(
                "missing-" + UUID.randomUUID() + "@example.com",
                List.of("ADMIN"),
                session.getId(),
                existingUser.getTokenVersion()
        );

        mockMvc.perform(
                get("/api/users/me")
                        .with(bearerToken(token))
        )
        .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldAllowAdminToAccessAdminUserList()
            throws Exception {

        User admin = createUser(
                "ADMIN",
                AccountStatus.ACTIVE
        );

        String token = createAccessToken(
                admin,
                "ADMIN"
        );

        mockMvc.perform(
                get("/api/admin/users")
                        .with(bearerToken(token))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content").isArray())
        .andExpect(jsonPath("$.content[0].email")
                .value(admin.getEmail()));
    }

    @Test
    void shouldDenyCustomerAccessToAdminUserList()
            throws Exception {

        User customer = createUser(
                "CUSTOMER",
                AccountStatus.ACTIVE
        );

        String token = createAccessToken(
                customer,
                "ADMIN"
        );

        mockMvc.perform(
                get("/api/admin/users")
                        .with(bearerToken(token))
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void shouldDenyTechnicianAccessToAdminUserList()
            throws Exception {

        User technician = createUser(
                "TECHNICIAN",
                AccountStatus.ACTIVE
        );

        String token = createAccessToken(
                technician,
                "ADMIN"
        );

        mockMvc.perform(
                get("/api/admin/users")
                        .with(bearerToken(token))
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectUnauthenticatedAdminUserListAccess()
            throws Exception {

        mockMvc.perform(
                get("/api/admin/users")
        )
        .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectAdminUserListWithInvalidPageSize()
            throws Exception {

        User admin = createUser(
                "ADMIN",
                AccountStatus.ACTIVE
        );

        String token = createAccessToken(
                admin,
                "ADMIN"
        );

        mockMvc.perform(
                get("/api/admin/users")
                        .param("page", "0")
                        .param("size", "101")
                        .with(bearerToken(token))
        )
        .andExpect(status().isBadRequest());
    }
}