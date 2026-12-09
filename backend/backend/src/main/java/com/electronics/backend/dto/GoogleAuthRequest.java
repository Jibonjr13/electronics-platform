package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GoogleAuthRequest(

        @NotBlank(message = "Google ID token is required")
        @Size(max = 10000)
        String idToken,

        String totpCode,

        String secondFactorMethod,

        String secondFactorCode

) {
}