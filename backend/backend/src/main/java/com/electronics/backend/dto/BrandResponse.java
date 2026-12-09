package com.electronics.backend.dto;

import java.time.LocalDateTime;

public record BrandResponse(
    Long id,
    String name,
    String slug,
    String description,
    String logoUrl,
    boolean isActive,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}