package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryUpdateRequest(

    @NotBlank(message = "Category name is required")
    @Size(max = 100, message = "Category name cannot exceed 100 characters")
    String name,

    @NotBlank(message = "Category slug is required")
    @Size(max = 120, message = "Category slug cannot exceed 120 characters")
    String slug,

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    String description,

    Long parentId,

    @Size(max = 500, message = "Image URL cannot exceed 500 characters")
    String imageUrl,

    Boolean isActive

) {}