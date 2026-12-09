package com.electronics.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProductReviewRequest(

    @NotNull(message = "Order item ID is required")
    Long orderItemId,

    @NotNull(message = "Rating is required")
    @Min(value = 1, message = "Rating must be between 1 and 5")
    @Max(value = 5, message = "Rating must be between 1 and 5")
    Integer rating,

    @Size(max = 150, message = "Title cannot exceed 150 characters")
    String title,

    @Size(max = 2000, message = "Comment cannot exceed 2000 characters")
    String comment

) {}