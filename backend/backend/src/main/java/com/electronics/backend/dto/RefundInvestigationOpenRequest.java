
package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefundInvestigationOpenRequest(

    @NotBlank(message = "Investigation reason is required")
    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    String reason

) {}
