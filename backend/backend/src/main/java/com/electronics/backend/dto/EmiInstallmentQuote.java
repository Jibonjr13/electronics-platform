package com.electronics.backend.dto;

import java.math.BigDecimal;

public record EmiInstallmentQuote(Integer months, BigDecimal monthlyInstallment,
     BigDecimal totalPayable
) {}
