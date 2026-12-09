package com.electronics.backend.dto;

import com.electronics.backend.enums.AccountStatus;

import java.time.LocalDateTime;
import java.util.List;

public record AdminUserResponse(

    Long id,

    String name,

    String email,

    String phone,

    AccountStatus accountStatus,

    List<String> roles,

    LocalDateTime emailVerifiedAt,

    LocalDateTime createdAt,

    LocalDateTime updatedAt

) {
}