package com.electronics.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmailVerificationRequest(

        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address")
        @Size(max = 255)
        String email,

        @NotBlank(message = "Verification code is required")
        @Pattern(
                regexp = "^[0-9]{6}$",
                message = "Verification code must contain exactly 6 digits"
        )
        String otp

) {
}