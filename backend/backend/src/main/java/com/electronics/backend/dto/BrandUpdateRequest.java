package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BrandUpdateRequest(

    @NotBlank(message = "Brand name is required")
    @Size(max = 100)
    String name,

    @NotBlank(message = "Brand slug is required")
    @Size(max = 120)
    String slug,

    @Size(max = 500)
    String description,

    @Size(max = 500)
    String logoUrl,

    Boolean isActive

) {}