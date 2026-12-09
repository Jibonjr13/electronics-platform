package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ExternalAccountLinkRequest(
    @NotBlank @Size(max = 20000) String credential,
    @NotBlank @Size(max = 72) String currentPassword,
    @Size(max = 256) String nonce
) { }
