package com.electronics.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

public record CategoryResponse(
    Long id,
    String name,
    String slug,
    String description,
    Long parentId,
    String imageUrl,
    boolean isActive,
    List<CategoryResponse> children,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}