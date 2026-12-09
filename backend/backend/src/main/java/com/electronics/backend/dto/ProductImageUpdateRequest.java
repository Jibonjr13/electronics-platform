
package com.electronics.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProductImageUpdateRequest(

    @NotBlank(message = "Image URL is required")
    @Size(max = 500, message = "Image URL cannot exceed 500 characters")
    String imageUrl,

    @Size(max = 255, message = "Alt text cannot exceed 255 characters")
    String altText,

    @NotNull(message = "Display order is required")
    @Min(value = 0, message = "Display order cannot be negative")
    Integer displayOrder

) {}
