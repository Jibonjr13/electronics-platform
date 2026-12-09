package com.electronics.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record EmiOfferResponse(Long id, String issuerCode, String issuerName, String offerName,
    BigDecimal minimumAmount, BigDecimal interestRate, LocalDateTime startsAt, LocalDateTime endsAt, String status,
    List<Integer> installmentOptions, List<String> issuerAliases, List<Long> eligibleProductIds,
    List<Long> excludedProductIds, List<Long> eligibleCategoryIds, List<Long> excludedCategoryIds,
    List<EmiInstallmentQuote> installmentQuotes
) {}
