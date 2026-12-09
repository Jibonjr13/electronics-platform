
package com.electronics.backend.dto;

public record ProductReviewLikeResponse(

    Long targetId,

    long likeCount,

    boolean likedByCurrentUser

) {}
