
package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record SpecificationOptionRequest(

    @NotNull
    @Positive
    Long attributeId,

    @NotBlank
    @Size(max = 150)
    String value,

    @NotNull
    @PositiveOrZero
    Integer sortOrder

) {}
