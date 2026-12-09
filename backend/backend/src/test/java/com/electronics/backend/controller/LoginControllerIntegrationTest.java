
package com.electronics.backend.controller;

import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserSession;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;
import com.electronics.backend.security.TokenGenerator;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LoginControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserSessionRepository userSessionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TokenGenerator tokenGenerator;

    @Autowired
    private EntityManager entityManager;


    // Helper method to create an active user
    private User createActiveUser(String email, String password) {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User user = new User();

        user.setName("Login Test User");
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(customerRole)));

        return userRepository.save(user);
    }



        // Helper method to create a refresh token session
        private UserSession createRefreshSession(
                User user,
                String refreshToken,
                LocalDateTime expiresAt
        ) {

        UserSession session = new UserSession();

        session.setUser(user);

        session.setRefreshTokenHash(
                tokenGenerator.hashToken(refreshToken)
        );

        session.setExpiresAt(expiresAt);

        session.setFamilyId(java.util.UUID.randomUUID().toString());

        session.setAbsoluteExpiresAt(LocalDateTime.now().plusDays(90));

        session.setLastUsedAt(LocalDateTime.now());

        return userSessionRepository.saveAndFlush(session);
        }


    // 1. Successful login
    @Test
    void shouldLoginSuccessfullyWithValidCredentials() throws Exception {

        String email = "login-" + UUID.randomUUID() + "@example.com";
        String password = "TestPassword123!";

        User user = createActiveUser(email, password);

        String response = mockMvc.perform(
                post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "%s",
                                    "password": "%s"
                                }
                                """.formatted(email, password))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty())
        .andExpect(jsonPath("$.refreshToken").isNotEmpty())
        .andExpect(jsonPath("$.tokenType").value("Bearer"))
        .andExpect(jsonPath("$.expiresIn").isNumber())
        .andReturn()
        .getResponse()
        .getContentAsString();

        Matcher matcher = Pattern.compile(
                "\"refreshToken\"\\s*:\\s*\"([^\"]+)\""
        ).matcher(response);

        assertTrue(matcher.find());

        String refreshToken = matcher.group(1);

        assertNotNull(refreshToken);
        assertFalse(refreshToken.isBlank());

        List<UserSession> sessions = userSessionRepository.findAll();

        UserSession savedSession = sessions.stream()
                .filter(session ->
                        session.getUser().getId().equals(user.getId())
                )
                .findFirst()
                .orElseThrow();

        assertEquals(
                tokenGenerator.hashToken(refreshToken),
                savedSession.getRefreshTokenHash()
        );

        assertNotEquals(
                refreshToken,
                savedSession.getRefreshTokenHash()
        );

        assertEquals(0, user.getFailedLoginAttempts());
        assertNull(user.getLockedUntil());
    }


    // 2. Invalid email format
    @Test
    void shouldRejectInvalidEmailFormat() throws Exception {

        mockMvc.perform(
                post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "invalid-email",
                                    "password": "TestPassword123!"
                                }
                                """)
        )
        .andExpect(status().isBadRequest());
    }


    // 3. Blank password
    @Test
    void shouldRejectBlankPassword() throws Exception {

        mockMvc.perform(
                post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "test@example.com",
                                    "password": ""
                                }
                                """)
        )
        .andExpect(status().isBadRequest());
    }


    // 4. Incorrect password
    @Test
    void shouldRejectLoginWithIncorrectPassword() throws Exception {

        String email = "wrong-password-" + UUID.randomUUID()
                + "@example.com";

        createActiveUser(email, "CorrectPassword123!");

        mockMvc.perform(
                post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "%s",
                                    "password": "WrongPassword123!"
                                }
                                """.formatted(email))
        )
        .andExpect(status().isUnauthorized());
    }


    // 5. Unknown email
    @Test
    void shouldRejectLoginWithUnknownEmail() throws Exception {

        String email = "unknown-" + UUID.randomUUID()
                + "@example.com";

        mockMvc.perform(
                post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "%s",
                                    "password": "SomePassword123!"
                                }
                                """.formatted(email))
        )
        .andExpect(status().isUnauthorized());
    }


    // 6. Failed login attempts should increase
    @Test
    void shouldIncreaseFailedLoginAttemptsWhenPasswordIsIncorrect()
            throws Exception {

        String email = "failed-attempt-" + UUID.randomUUID()
                + "@example.com";

        createActiveUser(email, "CorrectPassword123!");

        mockMvc.perform(
                post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "%s",
                                    "password": "WrongPassword123!"
                                }
                                """.formatted(email))
        )
        .andExpect(status().isUnauthorized());

        User user = userRepository.findByEmail(email)
                .orElseThrow();

        assertEquals(1, user.getFailedLoginAttempts());
        assertNull(user.getLockedUntil());
    }


    // 7. Account should be locked after five failed attempts
    @Test
    void shouldLockAccountAfterFiveFailedLoginAttempts()
            throws Exception {

        String email = "account-lock-" + UUID.randomUUID()
                + "@example.com";

        createActiveUser(email, "CorrectPassword123!");

        for (int i = 1; i <= 5; i++) {

            mockMvc.perform(
                    post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "%s",
                                        "password": "WrongPassword123!"
                                    }
                                    """.formatted(email))
            )
            .andExpect(status().isUnauthorized());
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow();

        assertEquals(5, user.getFailedLoginAttempts());

        assertNotNull(user.getLockedUntil());

        assertTrue(
                user.getLockedUntil().isAfter(LocalDateTime.now())
        );
    }


    // 8. Correct password should not work while account is locked
    @Test
    void shouldRejectCorrectPasswordWhileAccountIsLocked()
            throws Exception {

        String email = "locked-login-" + UUID.randomUUID()
                + "@example.com";

        createActiveUser(email, "CorrectPassword123!");

        // Five incorrect password attempts
        for (int i = 1; i <= 5; i++) {

            mockMvc.perform(
                    post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "%s",
                                        "password": "WrongPassword123!"
                                    }
                                    """.formatted(email))
            )
            .andExpect(status().isUnauthorized());
        }

        // Attempt login with correct password
        mockMvc.perform(
                post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "%s",
                                    "password": "CorrectPassword123!"
                                }
                                """.formatted(email))
        )
        .andExpect(status().isTooManyRequests());

        User user = userRepository.findByEmail(email)
                .orElseThrow();

        assertEquals(5, user.getFailedLoginAttempts());
        assertNotNull(user.getLockedUntil());
    }





    // 9. Account should be unlocked after lock expiration
    @Test
    void shouldAllowLoginAfterLockExpiration() throws Exception {

        String email = "expired-lock-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "CorrectPassword123!");

        user.setFailedLoginAttempts(5);
        user.setLockedUntil(LocalDateTime.now().minusMinutes(1));

        userRepository.saveAndFlush(user);

        mockMvc.perform(
                post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "%s",
                                    "password": "CorrectPassword123!"
                                }
                                """.formatted(email))
        )
        .andExpect(status().isOk());

        User updatedUser = userRepository.findByEmail(email)
                .orElseThrow();

        assertEquals(0, updatedUser.getFailedLoginAttempts());
        assertNull(updatedUser.getLockedUntil());
    }


    // 10. Failed attempts should restart after lock expiration
    @Test
    void shouldRestartFailedAttemptsAfterLockExpiration()
            throws Exception {

        String email = "expired-wrong-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "CorrectPassword123!");

        user.setFailedLoginAttempts(5);
        user.setLockedUntil(LocalDateTime.now().minusMinutes(1));

        userRepository.saveAndFlush(user);

        mockMvc.perform(
                post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "%s",
                                    "password": "WrongPassword123!"
                                }
                                """.formatted(email))
        )
        .andExpect(status().isUnauthorized());

        User updatedUser = userRepository.findByEmail(email)
                .orElseThrow();

        assertEquals(1, updatedUser.getFailedLoginAttempts());
        assertNull(updatedUser.getLockedUntil());
    }


    // 11. Repeated requests should not extend an active lock
    @Test
    void shouldNotExtendLockDurationForRepeatedLoginAttempts()
            throws Exception {

        String email = "repeated-lock-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "CorrectPassword123!");

        LocalDateTime originalLockedUntil =
                LocalDateTime.now().plusMinutes(10);

        user.setFailedLoginAttempts(5);
        user.setLockedUntil(originalLockedUntil);

        userRepository.saveAndFlush(user);

        for (int i = 0; i < 3; i++) {

            mockMvc.perform(
                    post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "email": "%s",
                                        "password": "WrongPassword123!"
                                    }
                                    """.formatted(email))
            )
            .andExpect(status().isUnauthorized());
        }

        User updatedUser = userRepository.findByEmail(email)
                .orElseThrow();

        assertEquals(5, updatedUser.getFailedLoginAttempts());

        assertEquals(
                originalLockedUntil,
                updatedUser.getLockedUntil()
        );
    }





    // 12. Valid refresh token should generate new tokens
    @Test
    void shouldRefreshTokensSuccessfully() throws Exception {

        String email = "refresh-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "TestPassword123!");

        String oldRefreshToken = tokenGenerator.generateToken();

        UserSession oldSession = createRefreshSession(
                user,
                oldRefreshToken,
                LocalDateTime.now().plusDays(7)
        );

        String response = mockMvc.perform(
                post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "refreshToken": "%s"
                                }
                                """.formatted(oldRefreshToken))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty())
        .andExpect(jsonPath("$.refreshToken").isNotEmpty())
        .andExpect(jsonPath("$.tokenType").value("Bearer"))
        .andExpect(jsonPath("$.expiresIn").isNumber())
        .andReturn()
        .getResponse()
        .getContentAsString();

        Matcher matcher = Pattern.compile(
                "\"refreshToken\"\\s*:\\s*\"([^\"]+)\""
        ).matcher(response);

        assertTrue(matcher.find());

        String newRefreshToken = matcher.group(1);

        assertNotEquals(oldRefreshToken, newRefreshToken);

        entityManager.flush();
        entityManager.refresh(oldSession);

        assertNotNull(oldSession.getRevokedAt());

        boolean newSessionExists = userSessionRepository.findAll()
                .stream()
                .anyMatch(session ->
                        session.getRefreshTokenHash().equals(
                                tokenGenerator.hashToken(newRefreshToken)
                        )
                );

        assertTrue(newSessionExists);
    }


    // 13. Old refresh token should not work again
    @Test
    void shouldRejectReusedRefreshToken() throws Exception {

        String email = "reuse-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "TestPassword123!");

        String refreshToken = tokenGenerator.generateToken();

        createRefreshSession(
                user,
                refreshToken,
                LocalDateTime.now().plusDays(7)
        );

        // First refresh should succeed
        mockMvc.perform(
                post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "refreshToken": "%s"
                                }
                                """.formatted(refreshToken))
        )
        .andExpect(status().isOk());

        // Reusing the old token should fail
        mockMvc.perform(
                post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "refreshToken": "%s"
                                }
                                """.formatted(refreshToken))
        )
        .andExpect(status().isUnauthorized());
    }



    // Additional security test: Reuse must revoke the entire token family.
    @Test
    void shouldRevokeEntireFamilyAfterRefreshTokenReuse() throws Exception {

        String email = "family-reuse-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "TestPassword123!");

        String familyId = UUID.randomUUID().toString();
        String oldToken = tokenGenerator.generateToken();
        String siblingToken = tokenGenerator.generateToken();

        UserSession oldSession = createRefreshSession(
                user, oldToken, LocalDateTime.now().plusDays(7)
        );

        oldSession.setFamilyId(familyId);
        userSessionRepository.saveAndFlush(oldSession);

        UserSession siblingSession = createRefreshSession(
                user, siblingToken, LocalDateTime.now().plusDays(7)
        );

        siblingSession.setFamilyId(familyId);
        userSessionRepository.saveAndFlush(siblingSession);

        // First use rotates the old token.
        mockMvc.perform(
                post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken": "%s"}
                                """.formatted(oldToken))
        ).andExpect(status().isOk());

        // Reuse of the old token must revoke every active session in its family.
        mockMvc.perform(
                post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken": "%s"}
                                """.formatted(oldToken))
        ).andExpect(status().isUnauthorized());

        entityManager.flush();
        entityManager.clear();

        List<UserSession> familySessions = userSessionRepository.findAll()
                .stream()
                .filter(session -> familyId.equals(session.getFamilyId()))
                .toList();

        assertTrue(familySessions.size() >= 3);

        assertTrue(
                familySessions.stream()
                        .allMatch(session -> session.getRevokedAt() != null),
                "Every session in the reused token family must be revoked"
        );
    }


    // Additional security test: Absolute expiry must be enforced.
    @Test
    void shouldRejectRefreshAfterAbsoluteExpiry() throws Exception {

        String email = "absolute-expiry-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "TestPassword123!");

        String refreshToken = tokenGenerator.generateToken();

        UserSession session = createRefreshSession(
                user,
                refreshToken,
                LocalDateTime.now().plusDays(7)
        );

        session.setAbsoluteExpiresAt(LocalDateTime.now().minusMinutes(1));
        userSessionRepository.saveAndFlush(session);

        mockMvc.perform(
                post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken": "%s"}
                                """.formatted(refreshToken))
        ).andExpect(status().isUnauthorized());

        entityManager.flush();
        entityManager.clear();

        UserSession updatedSession = userSessionRepository.findAll()
                .stream()
                .filter(item -> item.getRefreshTokenHash().equals(
                        tokenGenerator.hashToken(refreshToken)
                ))
                .findFirst()
                .orElseThrow();

        assertNotNull(
                updatedSession.getRevokedAt(),
                "Expired absolute session must be revoked"
        );
    }


    // Additional security test: Rotation must never exceed absolute expiry.
    @Test
    void shouldCapRotatedSessionAtAbsoluteExpiry() throws Exception {

        String email = "absolute-cap-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "TestPassword123!");

        String refreshToken = tokenGenerator.generateToken();

        LocalDateTime absoluteExpiry = LocalDateTime.now().plusMinutes(2);

        UserSession oldSession = createRefreshSession(
                user,
                refreshToken,
                LocalDateTime.now().plusDays(7)
        );

        oldSession.setAbsoluteExpiresAt(absoluteExpiry);
        userSessionRepository.saveAndFlush(oldSession);

        String response = mockMvc.perform(
                post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken": "%s"}
                                """.formatted(refreshToken))
        )
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();

        Matcher matcher = Pattern.compile(
                "\"refreshToken\"\\s*:\\s*\"([^\"]+)\""
        ).matcher(response);

        assertTrue(matcher.find(), "Replacement refresh token must exist");

        String newRefreshToken = matcher.group(1);
        String newTokenHash = tokenGenerator.hashToken(newRefreshToken);

        entityManager.flush();
        entityManager.clear();

        UserSession replacement = userSessionRepository.findAll()
                .stream()
                .filter(item -> newTokenHash.equals(item.getRefreshTokenHash()))
                .findFirst()
                .orElseThrow();

        assertEquals(
                replacement.getAbsoluteExpiresAt(),
                replacement.getExpiresAt(),
                "Rotated session idle expiry must be capped at absolute expiry"
        );

        assertFalse(
                replacement.getExpiresAt().isAfter(replacement.getAbsoluteExpiresAt()),
                "Idle expiry must never exceed persisted absolute session expiry"
        );
    }
    // 14. Invalid refresh token should be rejected
    @Test
    void shouldRejectInvalidRefreshToken() throws Exception {

        String invalidToken = tokenGenerator.generateToken();

        mockMvc.perform(
                post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "refreshToken": "%s"
                                }
                                """.formatted(invalidToken))
        )
        .andExpect(status().isUnauthorized());
    }


    // 15. Expired refresh token should be rejected
    @Test
    void shouldRejectExpiredRefreshToken() throws Exception {

        String email = "expired-refresh-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "TestPassword123!");

        String refreshToken = tokenGenerator.generateToken();

        createRefreshSession(
                user,
                refreshToken,
                LocalDateTime.now().minusMinutes(1)
        );

        mockMvc.perform(
                post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "refreshToken": "%s"
                                }
                                """.formatted(refreshToken))
        )
        .andExpect(status().isUnauthorized());
    }


    // 16. Revoked refresh token should be rejected
    @Test
    void shouldRejectRevokedRefreshToken() throws Exception {

        String email = "revoked-refresh-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "TestPassword123!");

        String refreshToken = tokenGenerator.generateToken();

        UserSession session = createRefreshSession(
                user,
                refreshToken,
                LocalDateTime.now().plusDays(7)
        );

        session.setRevokedAt(LocalDateTime.now());

        userSessionRepository.saveAndFlush(session);

        mockMvc.perform(
                post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "refreshToken": "%s"
                                }
                                """.formatted(refreshToken))
        )
        .andExpect(status().isUnauthorized());
    }


    // 17. Inactive account should not refresh tokens
    @Test
    void shouldRejectRefreshForBlockedAccount() throws Exception {

        String email = "blocked-refresh-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "TestPassword123!");

        user.setAccountStatus(AccountStatus.BLOCKED);

        userRepository.saveAndFlush(user);

        String refreshToken = tokenGenerator.generateToken();

        createRefreshSession(
                user,
                refreshToken,
                LocalDateTime.now().plusDays(7)
        );

        mockMvc.perform(
                post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "refreshToken": "%s"
                                }
                                """.formatted(refreshToken))
        )
        .andExpect(status().isUnauthorized());
    }




        // 18. Valid refresh token should be revoked after logout
        @Test
        void shouldLogoutSuccessfully() throws Exception {

        String email = "logout-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "TestPassword123!");

        String refreshToken = tokenGenerator.generateToken();

        UserSession session = createRefreshSession(
                user,
                refreshToken,
                LocalDateTime.now().plusDays(7)
        );

        mockMvc.perform(
                post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                        "refreshToken": "%s"
                                }
                                """.formatted(refreshToken))
        )
        .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.detach(session);

        UserSession updatedSession = userSessionRepository
                .findById(session.getId())
                .orElseThrow();

        assertNotNull(updatedSession.getRevokedAt());
        }


        // 19. Logged-out refresh token should be rejected
        @Test
        void shouldRejectRefreshAfterLogout() throws Exception {

        String email = "logout-refresh-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "TestPassword123!");

        String refreshToken = tokenGenerator.generateToken();

        createRefreshSession(
                user,
                refreshToken,
                LocalDateTime.now().plusDays(7)
        );

        mockMvc.perform(
                post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                        "refreshToken": "%s"
                                }
                                """.formatted(refreshToken))
        )
        .andExpect(status().isNoContent());

        mockMvc.perform(
                post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                        "refreshToken": "%s"
                                }
                                """.formatted(refreshToken))
        )
        .andExpect(status().isUnauthorized());
        }



        // 20. Unknown refresh token should still return 204
        @Test
        void shouldLogoutEvenWithUnknownRefreshToken() throws Exception {

        String unknownToken = tokenGenerator.generateToken();

        mockMvc.perform(
                post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                        "refreshToken": "%s"
                                }
                                """.formatted(unknownToken))
        )
        .andExpect(status().isNoContent());
        }




        // 21. Already revoked token should still return 204
        @Test
        void shouldLogoutWithAlreadyRevokedToken() throws Exception {

        String email = "already-logout-" + UUID.randomUUID()
                + "@example.com";

        User user = createActiveUser(email, "TestPassword123!");

        String refreshToken = tokenGenerator.generateToken();

        UserSession session = createRefreshSession(
                user,
                refreshToken,
                LocalDateTime.now().plusDays(7)
        );

        session.setRevokedAt(LocalDateTime.now());

        userSessionRepository.saveAndFlush(session);

        mockMvc.perform(
                post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                        "refreshToken": "%s"
                                }
                                """.formatted(refreshToken))
        )
        .andExpect(status().isNoContent());
        }


}
