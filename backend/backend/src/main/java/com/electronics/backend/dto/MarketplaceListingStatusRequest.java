package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record MarketplaceListingStatusRequest(
    @NotBlank @Pattern(regexp = "ACTIVE|SOLD|HIDDEN") String status
) {}
