package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BrandRequest(

    @NotBlank(message = "Brand name is required")
    @Size(max = 100, message = "Brand name cannot exceed 100 characters")
    String name,

    @NotBlank(message = "Brand slug is required")
    @Size(max = 120, message = "Brand slug cannot exceed 120 characters")
    String slug,

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    String description,

    @Size(max = 500, message = "Logo URL cannot exceed 500 characters")
    String logoUrl

) {}