package com.electronics.backend.dto;

public record ProductReviewSubmissionResult(
        ProductReviewResponse review,
        boolean created
) {
}