package com.electronics.backend.service;

import com.electronics.backend.dto.PasswordResetRequest;
import com.electronics.backend.entity.PasswordResetToken;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.exception.InvalidPasswordResetTokenException;
import com.electronics.backend.repository.PasswordResetTokenRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;
import com.electronics.backend.security.TokenGenerator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserSessionRepository sessionRepository;

    @Mock
    private TokenGenerator tokenGenerator;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthRateLimitService authRateLimitService;

    @InjectMocks
    private PasswordResetService passwordResetService;

    private User user;
    private PasswordResetToken resetToken;

    private final String rawToken = "test-reset-token";
    private final String tokenHash = "a".repeat(64);
    private final String newPassword = "MyNewPassword123!";

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setEmail("user@example.com");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setPasswordHash("old-password-hash");
        user.setFailedLoginAttempts(5);
        user.setLockedUntil(LocalDateTime.now().plusMinutes(10));
        user.setTokenVersion(0);

        resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(tokenHash);
        resetToken.setExpiresAt(LocalDateTime.now().plusMinutes(15));
    }

    private void stubValidTokenAndUser() {
        when(tokenGenerator.hashToken(rawToken))
                .thenReturn(tokenHash);

        // Initial lookup identifies the user.
        when(tokenRepository.findByTokenHash(tokenHash))
                .thenReturn(Optional.of(resetToken));

        when(userRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(user));

        // Locked lookup rechecks the token after locking the user.
        when(tokenRepository.findByTokenHashForUpdate(tokenHash))
                .thenReturn(Optional.of(resetToken));
    }

    private void stubRateLimitAllowed() {
        when(authRateLimitService.allowRequest(
                anyString(),
                anyInt(),
                any(Duration.class),
                any(Duration.class)
        )).thenReturn(true);
    }

    @Test
    void shouldResetPasswordSuccessfully() {
        stubValidTokenAndUser();
        stubRateLimitAllowed();

        when(passwordEncoder.matches(newPassword, "old-password-hash"))
                .thenReturn(false);

        when(passwordEncoder.encode(newPassword))
                .thenReturn("new-password-hash");

        PasswordResetRequest request =
                new PasswordResetRequest(rawToken, newPassword);

        passwordResetService.resetPassword(request);

        assertEquals("new-password-hash", user.getPasswordHash());
        assertNotNull(user.getPasswordChangedAt());
        assertEquals(0, user.getFailedLoginAttempts());
        assertNull(user.getLockedUntil());
        assertEquals(1, user.getTokenVersion());
        assertNotNull(resetToken.getUsedAt());

        verify(sessionRepository).revokeAllActiveSessionsByUserId(
                eq(1L),
                any(LocalDateTime.class)
        );
    }

    @Test
    void shouldRejectInvalidToken() {
        when(tokenGenerator.hashToken(rawToken))
                .thenReturn(tokenHash);

        when(tokenRepository.findByTokenHash(tokenHash))
                .thenReturn(Optional.empty());

        PasswordResetRequest request =
                new PasswordResetRequest(rawToken, newPassword);

        assertThrows(
                InvalidPasswordResetTokenException.class,
                () -> passwordResetService.resetPassword(request)
        );

        verify(userRepository, never()).findByIdForUpdate(anyLong());
        verify(passwordEncoder, never()).encode(anyString());
        verify(sessionRepository, never())
                .revokeAllActiveSessionsByUserId(
                        anyLong(), any(LocalDateTime.class)
                );
    }

    @Test
    void shouldRejectExpiredToken() {
        resetToken.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        stubValidTokenAndUser();

        PasswordResetRequest request =
                new PasswordResetRequest(rawToken, newPassword);

        assertThrows(
                InvalidPasswordResetTokenException.class,
                () -> passwordResetService.resetPassword(request)
        );

        verify(passwordEncoder, never()).encode(anyString());
        verify(sessionRepository, never())
                .revokeAllActiveSessionsByUserId(
                        anyLong(), any(LocalDateTime.class)
                );
    }

    @Test
    void shouldRejectAlreadyUsedToken() {
        resetToken.setUsedAt(LocalDateTime.now().minusMinutes(1));
        stubValidTokenAndUser();

        PasswordResetRequest request =
                new PasswordResetRequest(rawToken, newPassword);

        assertThrows(
                InvalidPasswordResetTokenException.class,
                () -> passwordResetService.resetPassword(request)
        );

        verify(passwordEncoder, never()).encode(anyString());
        verify(sessionRepository, never())
                .revokeAllActiveSessionsByUserId(
                        anyLong(), any(LocalDateTime.class)
                );
    }

    @Test
    void shouldRejectPasswordExceedingBcryptLimit() {
        stubValidTokenAndUser();
        stubRateLimitAllowed();

        String longPassword = "a".repeat(73);

        PasswordResetRequest request =
                new PasswordResetRequest(rawToken, longPassword);

        assertThrows(
                IllegalArgumentException.class,
                () -> passwordResetService.resetPassword(request)
        );

        verify(passwordEncoder, never()).encode(anyString());
        verify(sessionRepository, never())
                .revokeAllActiveSessionsByUserId(
                        anyLong(), any(LocalDateTime.class)
                );
    }
}