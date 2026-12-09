package com.electronics.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ProductReviewCommentResponse(
        Long id,
        Long productId,
        Long parentCommentId,
        Long authorId,
        String authorUsername,
        String authorName,
        String authorAvatarUrl,
        String content,
        LocalDateTime createdAt,
        LocalDateTime editedAt,
        long likeCount,
        boolean likedByCurrentUser,
        List<ProductReviewCommentResponse> replies
) {}
