
package com.electronics.backend.dto;

import com.electronics.backend.enums.SpecificationDataType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SpecificationAttributeRequest(

    @NotBlank
    @Size(max = 100)
    String name,

    @NotBlank
    @Size(max = 120)
    @Pattern(
        regexp = "^[a-z][a-z0-9_]*$",
        message = "Code must start with a lowercase letter and contain only lowercase letters, numbers, and underscores"
    )
    String code,

    @NotNull
    SpecificationDataType dataType,

    @Size(max = 30)
    String unit,

    @NotNull
    Boolean isFilterable,

    @NotNull
    Boolean isComparable

) {}
