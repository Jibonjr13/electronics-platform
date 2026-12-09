package com.electronics.backend.dto;

public record BrowserAuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {
}