
package com.electronics.backend.dto;

import com.electronics.backend.enums.AccountStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminUserStatusChangeRequest(

        @NotNull(message = "Account status is required")
        AccountStatus status,

        @NotBlank(message = "Reason is required")
        @Size(
                max = 500,
                message = "Reason cannot exceed 500 characters"
        )
        String reason

) {
}
