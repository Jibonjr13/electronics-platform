package com.electronics.backend.service;

import com.electronics.backend.dto.ForgotPasswordRequest;
import com.electronics.backend.dto.ForgotPasswordResponse;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.UserRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ForgotPasswordServiceTest {

    private static final String MESSAGE =
            "If an account exists for this email, password reset instructions will be sent.";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenService passwordResetTokenService;

    @Mock
    private EmailService emailService;

    @Mock
    private EmailOutboxService emailOutboxService;

    @InjectMocks
    private ForgotPasswordService forgotPasswordService;

    @Test
    void shouldReturnGenericResponseWhenEmailDoesNotExist() {
        when(userRepository.findByEmailForUpdate("unknown@gmail.com"))
                .thenReturn(Optional.empty());

        ForgotPasswordResponse response =
                forgotPasswordService.forgotPassword(
                        new ForgotPasswordRequest("unknown@gmail.com")
                );

        assertEquals(MESSAGE, response.message());

        verify(userRepository).findByEmailForUpdate("unknown@gmail.com");
        verifyNoInteractions(
                passwordResetTokenService,
                emailService,
                emailOutboxService
        );
    }

    @Test
    void shouldCreateResetTokenAndQueueEmailForActiveUser() {
        User user = new User();
        user.setName("Test User");
        user.setEmail("user@gmail.com");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());

        when(userRepository.findByEmailForUpdate("user@gmail.com"))
                .thenReturn(Optional.of(user));

        when(passwordResetTokenService.createResetToken(user))
                .thenReturn("raw-reset-token");

        when(emailService.buildPasswordResetEmailContent(
                "Test User", "raw-reset-token"
        )).thenReturn("<html>Reset Password</html>");

        ForgotPasswordResponse response =
                forgotPasswordService.forgotPassword(
                        new ForgotPasswordRequest("user@gmail.com")
                );

        assertEquals(MESSAGE, response.message());

        verify(passwordResetTokenService).createResetToken(user);
        verify(emailService).buildPasswordResetEmailContent(
                "Test User", "raw-reset-token"
        );
        verify(emailOutboxService).enqueueEmail(
                "PASSWORD_RESET",
                "user@gmail.com",
                "Reset Your Electronics Platform Password",
                "<html>Reset Password</html>"
        );
    }

    @Test
    void shouldNotCreateTokenForInactiveUser() {
        User user = new User();
        user.setName("Test User");
        user.setEmail("user@gmail.com");
        user.setAccountStatus(AccountStatus.DISABLED);

        when(userRepository.findByEmailForUpdate("user@gmail.com"))
                .thenReturn(Optional.of(user));

        ForgotPasswordResponse response =
                forgotPasswordService.forgotPassword(
                        new ForgotPasswordRequest("user@gmail.com")
                );

        assertEquals(MESSAGE, response.message());

        verify(userRepository).findByEmailForUpdate("user@gmail.com");
        verifyNoInteractions(
                passwordResetTokenService,
                emailService,
                emailOutboxService
        );
    }

    @Test
    void shouldNormalizeEmailBeforeSearching() {
        when(userRepository.findByEmailForUpdate("user@gmail.com"))
                .thenReturn(Optional.empty());

        ForgotPasswordResponse response =
                forgotPasswordService.forgotPassword(
                        new ForgotPasswordRequest(" USER@GMAIL.COM ")
                );

        assertEquals(MESSAGE, response.message());
        verify(userRepository).findByEmailForUpdate("user@gmail.com");
    }
}