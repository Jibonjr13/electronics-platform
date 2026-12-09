package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GoogleAccountLinkRequest(

        @NotBlank(message = "Google ID token is required")
        @Size(max = 10000, message = "Invalid Google ID token")
        String idToken,

        @NotBlank(message = "Current password is required")
        @Size(max = 128, message = "Invalid password")
        String currentPassword

) {
}