package com.electronics.backend.service;

import com.electronics.backend.dto.ForgotPasswordRequest;
import com.electronics.backend.dto.ForgotPasswordResponse;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.entity.User;
import com.electronics.backend.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
public class ForgotPasswordService {

    private static final String RESPONSE_MESSAGE =
            "If an account exists for this email, password reset instructions will be sent.";

    private final UserRepository userRepository;
    private final PasswordResetTokenService passwordResetTokenService;
    private final EmailService emailService;
    private final EmailOutboxService emailOutboxService;

    public ForgotPasswordService(
            UserRepository userRepository,
            PasswordResetTokenService passwordResetTokenService,
            EmailService emailService,
            EmailOutboxService emailOutboxService
    ) {
        this.userRepository = userRepository;
        this.passwordResetTokenService = passwordResetTokenService;
        this.emailService = emailService;
        this.emailOutboxService = emailOutboxService;
    }

    @Transactional
    public ForgotPasswordResponse forgotPassword(
            ForgotPasswordRequest request
    ) {

        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        // Lock user first to serialize concurrent reset requests.
        Optional<User> userOptional =
                userRepository.findByEmailForUpdate(email);

        if (userOptional.isEmpty()) {
            return new ForgotPasswordResponse(RESPONSE_MESSAGE);
        }

        User user = userOptional.get();

        if (user.getAccountStatus() != AccountStatus.ACTIVE
                || user.getEmailVerifiedAt() == null) {

            return new ForgotPasswordResponse(RESPONSE_MESSAGE);
        }

        String rawToken =
                passwordResetTokenService.createResetToken(user);

        String emailContent =
                emailService.buildPasswordResetEmailContent(
                        user.getName(),
                        rawToken
                );

        emailOutboxService.enqueueEmail(
                "PASSWORD_RESET",
                user.getEmail(),
                "Reset Your Electronics Platform Password",
                emailContent
        );

        return new ForgotPasswordResponse(RESPONSE_MESSAGE);
    }
}