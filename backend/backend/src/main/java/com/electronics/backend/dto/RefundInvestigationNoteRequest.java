
package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefundInvestigationNoteRequest(

    @NotBlank(message = "Note is required")
    @Size(max = 1000, message = "Note cannot exceed 1000 characters")
    String note

) {}
