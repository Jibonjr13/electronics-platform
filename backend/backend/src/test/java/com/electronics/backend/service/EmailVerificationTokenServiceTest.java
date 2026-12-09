package com.electronics.backend.service;

import com.electronics.backend.entity.EmailVerificationToken;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.EmailVerificationTokenRepository;
import com.electronics.backend.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailVerificationTokenServiceTest {

    private static final String SECRET =
            "test-only-email-otp-hmac-secret-at-least-32-bytes";

    @Mock
    private EmailVerificationTokenRepository tokenRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailOutboxService emailOutboxService;

    @Mock
    private EmailService emailService;

    @Mock
    private AuthRateLimitService authRateLimitService;

    @InjectMocks
    private EmailVerificationTokenService tokenService;

    private User user;
    private EmailVerificationToken token;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
                tokenService, "otpHmacSecret", SECRET
        );

        user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");
        user.setAccountStatus(AccountStatus.PENDING_VERIFICATION);

        token = new EmailVerificationToken();
        token.setUser(user);
        token.setTokenHash(hashOtp("123456"));
        token.setExpiresAt(LocalDateTime.now().plusMinutes(5));
        token.setCreatedAt(LocalDateTime.now());
        token.setAttemptCount(0);

        lenient().when(authRateLimitService.allowRequest(
                anyString(), anyInt(), any(), any()
        )).thenReturn(true);

        lenient().when(userRepository.findByEmailForUpdate("test@example.com"))
                .thenReturn(Optional.of(user));

        lenient().when(tokenRepository.findTopByUserIdOrderByCreatedAtDesc(1L))
                .thenReturn(Optional.of(token));
    }

    @Test
    void shouldVerifyEmailSuccessfully() {
        withTransactionSynchronization(() ->
                tokenService.verifyEmail("test@example.com", "123456")
        );

        assertEquals(AccountStatus.ACTIVE, user.getAccountStatus());
        assertNotNull(user.getEmailVerifiedAt());
        assertNotNull(token.getUsedAt());
        assertEquals(1, token.getAttemptCount());

        verify(userRepository).save(user);
        verify(tokenRepository).save(token);
    }

    @Test
    void shouldRejectIncorrectOtpAndPersistAttempt() {
        assertThrows(
                ResponseStatusException.class,
                () -> tokenService.verifyEmail(
                        "test@example.com", "654321"
                )
        );

        assertEquals(1, token.getAttemptCount());
        assertNull(token.getUsedAt());
        verify(tokenRepository).save(token);
    }

    @Test
    void shouldRejectExpiredOtp() {
        token.setExpiresAt(LocalDateTime.now().minusSeconds(1));

        assertThrows(
                ResponseStatusException.class,
                () -> tokenService.verifyEmail(
                        "test@example.com", "123456"
                )
        );

        assertEquals(0, token.getAttemptCount());
        verify(tokenRepository, never()).save(token);
    }

    @Test
    void shouldRejectAlreadyUsedOtp() {
        token.setUsedAt(LocalDateTime.now());

        assertThrows(
                ResponseStatusException.class,
                () -> tokenService.verifyEmail(
                        "test@example.com", "123456"
                )
        );

        verify(userRepository, never()).save(any());
    }

    @Test
    void shouldRejectOtpAfterMaximumAttempts() {
        token.setAttemptCount(5);

        assertThrows(
                ResponseStatusException.class,
                () -> tokenService.verifyEmail(
                        "test@example.com", "123456"
                )
        );

        verify(tokenRepository, never()).save(token);
    }

    @Test
    void shouldRejectMalformedOtp() {
        assertThrows(
                ResponseStatusException.class,
                () -> tokenService.verifyEmail(
                        "test@example.com", "12AB56"
                )
        );

        verify(userRepository, never()).findByEmailForUpdate(anyString());
    }

    private static String hashOtp(String otp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    SECRET.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            ));

            return HexFormat.of().formatHex(
                    mac.doFinal(otp.getBytes(StandardCharsets.UTF_8))
            );
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static void withTransactionSynchronization(Runnable action) {
        TransactionSynchronizationManager.initSynchronization();
        try {
            action.run();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}