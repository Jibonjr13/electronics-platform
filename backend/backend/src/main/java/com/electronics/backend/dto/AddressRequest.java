
package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(

    @NotBlank
    @Size(max = 150)
    String fullName,

    @NotBlank
    @Size(min = 7, max = 20)
    @Pattern(regexp = "^[0-9+()\\-\\s]+$")
    String phone,

    @NotBlank
    @Size(max = 255)
    String addressLine,

    @Size(max = 100)
    String area,

    @NotBlank
    @Size(max = 100)
    String city,

    @NotBlank
    @Size(max = 100)
    String district,

    @Size(max = 100)
    String division,

    @Size(max = 20)
    String postalCode,

    @NotBlank
    @Size(max = 100)
    String country,

    boolean isDefault

) {}
