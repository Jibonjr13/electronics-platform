
package com.electronics.backend.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record ProductSpecificationRequest(

    @NotNull
    @Positive
    Long productId,

    @NotNull
    @Positive
    Long attributeId,

    String textValue,

    @Digits(integer = 14, fraction = 4)
    BigDecimal numberValue,

    Boolean booleanValue,

    @Positive
    Long optionId

) {}
