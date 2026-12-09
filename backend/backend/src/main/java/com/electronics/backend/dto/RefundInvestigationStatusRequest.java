
package com.electronics.backend.dto;

import com.electronics.backend.enums.RefundInvestigationStatus;

import jakarta.validation.constraints.NotNull;

public record RefundInvestigationStatusRequest(

    @NotNull(message = "Investigation status is required")
    RefundInvestigationStatus status

) {}
