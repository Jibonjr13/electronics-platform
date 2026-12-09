package com.electronics.backend.dto;

import java.math.BigDecimal;

public record ProductRatingSummaryResponse(
    Long totalReviews,
    BigDecimal averageRating
) {}