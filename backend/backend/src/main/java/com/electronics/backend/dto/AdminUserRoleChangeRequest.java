
package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AdminUserRoleChangeRequest(

        @NotBlank(message = "Role name is required")
        @Pattern(
                regexp = "ADMIN|TECHNICIAN",
                message = "Only ADMIN or TECHNICIAN role can be managed"
        )
        String roleName,

        @NotBlank(message = "Reason is required")
        @Size(
                max = 500,
                message = "Reason cannot exceed 500 characters"
        )
        String reason

) {
}
