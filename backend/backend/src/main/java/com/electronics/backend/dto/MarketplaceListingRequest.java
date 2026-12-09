package com.electronics.backend.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record MarketplaceListingRequest(
    @NotNull @Positive Long categoryId,
    @NotBlank @Size(max = 160) String title,
    @NotBlank @Size(max = 5000) String description,
    @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal price,
    @NotBlank @Pattern(regexp = "NEW|USED") String condition,
    @Size(max = 1000) String imageUrl,
    @NotBlank @Size(max = 100) String city,
    @NotBlank @Size(max = 100) String district,
    @Size(max = 100) String division,
    @Size(max = 10) java.util.List<@Size(max = 1000) String> imageUrls,
    @DecimalMin("-90.0") @DecimalMax("90.0") java.math.BigDecimal latitude,
    @DecimalMin("-180.0") @DecimalMax("180.0") java.math.BigDecimal longitude
) {}
