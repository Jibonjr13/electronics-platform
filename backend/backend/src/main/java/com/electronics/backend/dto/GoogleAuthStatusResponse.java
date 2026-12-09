package com.electronics.backend.dto;

import java.time.LocalDateTime;

public record GoogleAuthStatusResponse(
        boolean linked,
        String email,
        LocalDateTime linkedAt
) {
}