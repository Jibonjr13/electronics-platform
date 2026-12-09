package com.electronics.backend.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record EmiOfferRequest(
    @NotBlank @Pattern(regexp="^[A-Z0-9_-]{2,40}$") String issuerCode,
    @NotBlank @Size(max=120) String issuerName,
    @NotBlank @Size(max=160) String offerName,
    @NotNull @DecimalMin("0.01") BigDecimal minimumAmount,
    @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal interestRate,
    @NotNull LocalDateTime startsAt,
    @NotNull LocalDateTime endsAt,
    @NotEmpty @Size(max=12) List<@NotNull @Positive Integer> installmentOptions,
    @NotEmpty @Size(max=8) List<@NotBlank @Size(max=100) String> issuerAliases,
    @Size(max=100) List<@NotNull @Positive Long> eligibleProductIds,
    @Size(max=100) List<@NotNull @Positive Long> excludedProductIds,
    @Size(max=100) List<@NotNull @Positive Long> eligibleCategoryIds,
    @Size(max=100) List<@NotNull @Positive Long> excludedCategoryIds
) {}
