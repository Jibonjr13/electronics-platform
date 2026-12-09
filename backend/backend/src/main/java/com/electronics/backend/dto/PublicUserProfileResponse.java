package com.electronics.backend.dto;

import java.time.LocalDateTime;

/**
 * Public-safe profile data. Never add email, phone, credentials or security settings here.
 */
public record PublicUserProfileResponse(
        String name,
        String username,
        String avatarUrl,
        LocalDateTime joinedAt
) {}
