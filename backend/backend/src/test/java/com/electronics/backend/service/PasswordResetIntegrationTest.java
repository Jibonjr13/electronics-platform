package com.electronics.backend.service;

import com.electronics.backend.dto.PasswordResetRequest;
import com.electronics.backend.entity.PasswordResetToken;
import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserSession;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.exception.InvalidPasswordResetTokenException;
import com.electronics.backend.repository.PasswordResetTokenRepository;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;
import com.electronics.backend.security.TokenGenerator;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class PasswordResetIntegrationTest {

    @Autowired
    private PasswordResetService passwordResetService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordResetTokenRepository tokenRepository;

    @Autowired
    private UserSessionRepository sessionRepository;

    @Autowired
    private TokenGenerator tokenGenerator;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void shouldResetPasswordAndRevokeAllSessionsUsingRealDatabase() {

        // 1. Find CUSTOMER role
        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow(() ->
                        new IllegalStateException("CUSTOMER role not found")
                );

        // 2. Create a user
        User user = new User();

        user.setName("Password Reset Test User");
        user.setEmail(
                "reset-" + UUID.randomUUID() + "@example.com"
        );
        user.setPasswordHash(
                passwordEncoder.encode("OldPassword123!")
        );
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(3);
        user.setLockedUntil(
                LocalDateTime.now().plusMinutes(10)
        );

        user.setRoles(new HashSet<>(List.of(customerRole)));

        user = userRepository.save(user);

        Long userId = user.getId();

        // 3. Create first active session
        UserSession session1 = new UserSession();

        session1.setUser(user);
        session1.setRefreshTokenHash(
                tokenGenerator.hashToken(tokenGenerator.generateToken())
        );
        session1.setExpiresAt(
                LocalDateTime.now().plusDays(7)
        );
        session1.setFamilyId(java.util.UUID.randomUUID().toString());
        session1.setAbsoluteExpiresAt(LocalDateTime.now().plusDays(90));
        session1.setLastUsedAt(LocalDateTime.now());

        sessionRepository.save(session1);

        // 4. Create second active session
        UserSession session2 = new UserSession();

        session2.setUser(user);
        session2.setRefreshTokenHash(
                tokenGenerator.hashToken(tokenGenerator.generateToken())
        );
        session2.setExpiresAt(
                LocalDateTime.now().plusDays(7)
        );
        session2.setFamilyId(java.util.UUID.randomUUID().toString());
        session2.setAbsoluteExpiresAt(LocalDateTime.now().plusDays(90));
        session2.setLastUsedAt(LocalDateTime.now());

        sessionRepository.save(session2);

        // 5. Generate reset token
        String rawToken = tokenGenerator.generateToken();

        String tokenHash = tokenGenerator.hashToken(rawToken);

        PasswordResetToken resetToken = new PasswordResetToken();

        resetToken.setUser(user);
        resetToken.setTokenHash(tokenHash);
        resetToken.setExpiresAt(
                LocalDateTime.now().plusMinutes(15)
        );

        tokenRepository.save(resetToken);

        // 6. Prepare new password
        String newPassword = "MyNewPassword123!";

        PasswordResetRequest request =
                new PasswordResetRequest(rawToken, newPassword);

        // 7. Execute password reset
        passwordResetService.resetPassword(request);

        // 8. Verify password was updated
        User updatedUser = userRepository.findById(userId)
                .orElseThrow();

        assertTrue(
                passwordEncoder.matches(
                        newPassword,
                        updatedUser.getPasswordHash()
                )
        );

        // 9. Verify password changed time
        assertNotNull(updatedUser.getPasswordChangedAt());

        // 10. Verify failed login attempts reset
        assertEquals(0, updatedUser.getFailedLoginAttempts());

        // 11. Verify account lock cleared
        assertNull(updatedUser.getLockedUntil());

        // 12. Verify reset token marked as used
        PasswordResetToken savedToken =
                tokenRepository.findByTokenHash(tokenHash)
                        .orElseThrow();

        assertNotNull(savedToken.getUsedAt());

        // 13. Verify all sessions revoked
        List<UserSession> sessions = sessionRepository.findAll()
                .stream()
                .filter(session ->
                        session.getUser().getId().equals(userId)
                )
                .toList();

        assertEquals(2, sessions.size());

        assertTrue(
                sessions.stream().allMatch(
                        session -> session.getRevokedAt() != null
                )
        );

        // 14. Verify same token cannot be used again
        assertThrows(
                InvalidPasswordResetTokenException.class,
                () -> passwordResetService.resetPassword(request)
        );
    }
}