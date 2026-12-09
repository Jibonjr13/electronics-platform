package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordResetRequest(

        @NotBlank(message = "Reset token is required")
        @Size(max = 100, message = "Invalid reset token")
        String token,

        @NotBlank(message = "New password is required")
        @Size(
                min = 12,
                max = 128,
                message = "Password must be between 12 and 128 characters"
        )
        String newPassword

) {
}