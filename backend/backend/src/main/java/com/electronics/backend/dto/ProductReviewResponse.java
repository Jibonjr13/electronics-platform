package com.electronics.backend.dto;

import com.electronics.backend.enums.ProductReviewStatus;

import java.time.LocalDateTime;

public record ProductReviewResponse(
    Long id,
    Long productId,
    Long orderItemId,
    String reviewerName,
    Integer rating,
    String title,
    String comment,
    boolean verifiedPurchase,
    LocalDateTime createdAt,
    long likeCount,
    boolean likedByCurrentUser,
    ProductReviewStatus status
) {}