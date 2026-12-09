package com.electronics.backend.dto;

import com.electronics.backend.enums.AccountStatus;
import java.util.Set;

public record UserResponse(

    Long id,
    String name,
    String email,
    String phone,
    AccountStatus accountStatus,
    Set<String> roles,
    String username,
    String avatarUrl,
    String themePreference,
    boolean totpEnabled,
    boolean emailOtpEnabled,
    boolean smsOtpEnabled,
    boolean localPasswordSet,
    java.time.LocalDateTime createdAt,
    java.time.LocalDateTime emailVerifiedAt
) {
}
