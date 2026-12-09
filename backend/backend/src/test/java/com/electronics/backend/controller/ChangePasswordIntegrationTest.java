
package com.electronics.backend.controller;

import com.electronics.backend.dto.ChangePasswordRequest;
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

import jakarta.validation.Validator;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ChangePasswordIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;


    @Autowired
    private EntityManager entityManager;

    @Autowired
    private UserSessionRepository userSessionRepository;

    @Autowired
    private TokenGenerator tokenGenerator;

    @Autowired
    private Validator validator;


    @Test
    void shouldChangePasswordSuccessfully() throws Exception {

        String email = "change-password-" + UUID.randomUUID()
                + "@example.com";

        String currentPassword = "OldPassword123!";
        String newPassword = "NewPassword456!";

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User user = new User();

        user.setName("Change Password Test User");
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(currentPassword));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(customerRole)));

        user = userRepository.saveAndFlush(user);

        Long userId = user.getId();

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject(email)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "%s",
                                    "newPassword": "%s"
                                }
                                """.formatted(
                                        currentPassword,
                                        newPassword
                                ))
        )
        .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();

        User updatedUser = userRepository.findById(userId)
                .orElseThrow();

        assertTrue(
                passwordEncoder.matches(
                        newPassword,
                        updatedUser.getPasswordHash()
                )
        );

        assertFalse(
                passwordEncoder.matches(
                        currentPassword,
                        updatedUser.getPasswordHash()
                )
        );

        assertNotNull(updatedUser.getPasswordChangedAt());
    }



    @Test
    void shouldRejectPasswordChangeWhenCurrentPasswordIsIncorrect()
            throws Exception {

        String email = "wrong-password-" + UUID.randomUUID()
                + "@example.com";

        String currentPassword = "CorrectPassword123!";
        String wrongPassword = "WrongPassword123!";
        String newPassword = "NewPassword456!";

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User user = new User();

        user.setName("Change Password Test User");
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(currentPassword));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(customerRole)));

        user = userRepository.saveAndFlush(user);

        Long userId = user.getId();

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject(email)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "%s",
                                    "newPassword": "%s"
                                }
                                """.formatted(
                                        wrongPassword,
                                        newPassword
                                ))
        )
        .andExpect(status().isBadRequest());

        entityManager.flush();
        entityManager.clear();

        User unchangedUser = userRepository.findById(userId)
                .orElseThrow();

        assertTrue(
                passwordEncoder.matches(
                        currentPassword,
                        unchangedUser.getPasswordHash()
                )
        );

        assertFalse(
                passwordEncoder.matches(
                        newPassword,
                        unchangedUser.getPasswordHash()
                )
        );

        assertNull(unchangedUser.getPasswordChangedAt());
    }



    @Test
    void shouldRejectPasswordWhenNewPasswordIsSameAsCurrentPassword()
            throws Exception {

        String email = "same-password-" + UUID.randomUUID()
                + "@example.com";

        String currentPassword = "OldPassword123!";

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User user = new User();

        user.setName("Change Password Test User");
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(currentPassword));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(customerRole)));

        user = userRepository.saveAndFlush(user);

        Long userId = user.getId();

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject(email)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "%s",
                                    "newPassword": "%s"
                                }
                                """.formatted(
                                        currentPassword,
                                        currentPassword
                                ))
        )
        .andExpect(status().isBadRequest());

        entityManager.flush();
        entityManager.clear();

        User unchangedUser = userRepository.findById(userId)
                .orElseThrow();

        assertTrue(
                passwordEncoder.matches(
                        currentPassword,
                        unchangedUser.getPasswordHash()
                )
        );

        assertNull(unchangedUser.getPasswordChangedAt());
    }




    @Test
    void shouldRejectNewPasswordExceedingBcryptByteLimit()
            throws Exception {

        String email = "long-password-" + UUID.randomUUID()
                + "@example.com";

        String currentPassword = "OldPassword123!";

        // 73 ASCII characters = 73 bytes in UTF-8
        String newPassword = "A".repeat(73);

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User user = new User();

        user.setName("Change Password Test User");
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(currentPassword));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(customerRole)));

        user = userRepository.saveAndFlush(user);

        Long userId = user.getId();

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject(email)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "%s",
                                    "newPassword": "%s"
                                }
                                """.formatted(
                                        currentPassword,
                                        newPassword
                                ))
        )
        .andExpect(status().isBadRequest());

        entityManager.flush();
        entityManager.clear();

        User unchangedUser = userRepository.findById(userId)
                .orElseThrow();

        assertTrue(
                passwordEncoder.matches(
                        currentPassword,
                        unchangedUser.getPasswordHash()
                )
        );

        assertNull(unchangedUser.getPasswordChangedAt());
    }




    @Test
    void shouldRevokeAllActiveRefreshSessionsAfterPasswordChange()
            throws Exception {

        String email = "session-revoke-" + UUID.randomUUID()
                + "@example.com";

        String currentPassword = "OldPassword123!";
        String newPassword = "NewPassword456!";

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User user = new User();

        user.setName("Session Revocation Test User");
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(currentPassword));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(customerRole)));

        user = userRepository.saveAndFlush(user);

        Long userId = user.getId();

        // Create three active refresh token sessions
        for (int i = 0; i < 3; i++) {

            String refreshToken = tokenGenerator.generateToken();

            UserSession session = new UserSession();

            session.setUser(user);
            session.setRefreshTokenHash(
                    tokenGenerator.hashToken(refreshToken)
            );
            session.setExpiresAt(LocalDateTime.now().plusDays(7));
            session.setFamilyId(java.util.UUID.randomUUID().toString());
            session.setAbsoluteExpiresAt(LocalDateTime.now().plusDays(90));
            session.setLastUsedAt(LocalDateTime.now());

            userSessionRepository.save(session);
        }

        userSessionRepository.flush();

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject(email)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "%s",
                                    "newPassword": "%s"
                                }
                                """.formatted(
                                        currentPassword,
                                        newPassword
                                ))
        )
        .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();

        List<UserSession> sessions = userSessionRepository.findAll()
                .stream()
                .filter(session ->
                        session.getUser().getId().equals(userId)
                )
                .toList();

        assertEquals(3, sessions.size());

        for (UserSession session : sessions) {
            assertNotNull(session.getRevokedAt());
        }
    }



    @Test
    void shouldRejectPasswordChangeWhenUserIsNotAuthenticated()
            throws Exception {

        mockMvc.perform(
                put("/api/users/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "OldPassword123!",
                                    "newPassword": "NewPassword456!"
                                }
                                """)
        )
        .andExpect(status().isUnauthorized());
    }




    @Test
    void shouldRejectRequestWhenCurrentPasswordIsBlank()
            throws Exception {

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject("test@example.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "",
                                    "newPassword": "NewPassword456!"
                                }
                                """)
        )
        .andExpect(status().isBadRequest());
    }





    @Test
    void shouldRejectRequestWhenNewPasswordIsTooShort()
            throws Exception {

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject("test@example.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "OldPassword123!",
                                    "newPassword": "Short123!"
                                }
                                """)
        )
        .andExpect(status().isBadRequest());
    }




    @Test
    void shouldRejectRequestWhenNewPasswordExceeds128Characters()
            throws Exception {

        String newPassword = "A".repeat(129);

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject("test@example.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "OldPassword123!",
                                    "newPassword": "%s"
                                }
                                """.formatted(newPassword))
        )
        .andExpect(status().isBadRequest());
    }





    @Test
    void shouldAcceptNewPasswordOfExactly72Bytes()
            throws Exception {

        String email = "boundary-72-" + UUID.randomUUID()
                + "@example.com";

        String currentPassword = "OldPassword123!";
        String newPassword = "A".repeat(72);

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User user = new User();
        user.setName("Boundary Test User");
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(currentPassword));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(customerRole)));

        user = userRepository.saveAndFlush(user);

        Long userId = user.getId();

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject(email)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "%s",
                                    "newPassword": "%s"
                                }
                                """.formatted(currentPassword, newPassword))
        )
        .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();

        User updatedUser = userRepository.findById(userId)
                .orElseThrow();

        assertTrue(
                passwordEncoder.matches(
                        newPassword,
                        updatedUser.getPasswordHash()
                )
        );

        assertNotNull(updatedUser.getPasswordChangedAt());
    }




    @Test
    void shouldRejectRequestWhenPasswordFieldsAreNull()
            throws Exception {

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject("test@example.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": null,
                                    "newPassword": "NewPassword456!"
                                }
                                """)
        )
        .andExpect(status().isBadRequest());

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject("test@example.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "OldPassword123!",
                                    "newPassword": null
                                }
                                """)
        )
        .andExpect(status().isBadRequest());
    }




    @Test
    void shouldRejectRequestWhenPasswordFieldsContainOnlyWhitespace()
            throws Exception {

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject("test@example.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "   ",
                                    "newPassword": "NewPassword456!"
                                }
                                """)
        )
        .andExpect(status().isBadRequest());

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject("test@example.com")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "OldPassword123!",
                                    "newPassword": "            "
                                }
                                """)
        )
        .andExpect(status().isBadRequest());
    }




    @Test
    void shouldReturnNotFoundWhenAuthenticatedUserDoesNotExist()
            throws Exception {

        String email = "missing-user-" + UUID.randomUUID()
                + "@example.com";

        mockMvc.perform(
                put("/api/users/change-password")
                        .with(jwt().jwt(jwt -> jwt.subject(email)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "currentPassword": "OldPassword123!",
                                    "newPassword": "NewPassword456!"
                                }
                                """)
        )
        .andExpect(status().isNotFound());
    }



    @Test
    void shouldValidateNewPasswordLengthBoundary()
            throws Exception {

        ChangePasswordRequest validRequest =
                new ChangePasswordRequest(
                        "CurrentPassword123!",
                        "A".repeat(128)
                );

        ChangePasswordRequest invalidRequest =
                new ChangePasswordRequest(
                        "CurrentPassword123!",
                        "A".repeat(129)
                );

        assertTrue(
                validator.validate(validRequest).stream()
                        .noneMatch(violation ->
                                violation.getPropertyPath()
                                        .toString()
                                        .equals("newPassword")
                        )
        );

        assertTrue(
                validator.validate(invalidRequest).stream()
                        .anyMatch(violation ->
                                violation.getPropertyPath()
                                        .toString()
                                        .equals("newPassword")
                        )
        );
    }









}
