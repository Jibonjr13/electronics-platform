
package com.electronics.backend.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressUpdateRequest(

    @Size(max = 150)
    @Pattern(regexp = "(?s).*\\S.*")
    String fullName,

    @Size(min = 7, max = 20)
    @Pattern(regexp = "^[0-9+()\\-\\s]+$")
    @Pattern(regexp = "(?s).*\\S.*")
    String phone,

    @Size(max = 255)
    @Pattern(regexp = "(?s).*\\S.*")
    String addressLine,

    @Size(max = 100)
    String area,

    @Size(max = 100)
    @Pattern(regexp = "(?s).*\\S.*")
    String city,

    @Size(max = 100)
    @Pattern(regexp = "(?s).*\\S.*")
    String district,

    @Size(max = 100)
    String division,

    @Size(max = 20)
    String postalCode,

    @Size(max = 100)
    @Pattern(regexp = "(?s).*\\S.*")
    String country

) {}
