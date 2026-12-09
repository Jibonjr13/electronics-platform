
package com.electronics.backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

public record CategorySpecificationRequest(

    @NotNull
    @Positive
    Long categoryId,

    @NotNull
    @Positive
    Long attributeId,

    @NotNull
    Boolean isRequired,

    @NotNull
    @PositiveOrZero
    Integer sortOrder

) {}
