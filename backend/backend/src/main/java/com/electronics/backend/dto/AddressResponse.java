
package com.electronics.backend.dto;

import java.time.LocalDateTime;

public record AddressResponse(
    Long id,
    String fullName,
    String phone,
    String addressLine,
    String area,
    String city,
    String district,
    String division,
    String postalCode,
    String country,
    boolean isDefault,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}
