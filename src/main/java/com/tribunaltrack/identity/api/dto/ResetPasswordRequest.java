package com.tribunaltrack.identity.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Administrative password reset payload (Blueprint §7 Users PATCH sub-resource). */
public record ResetPasswordRequest(
        @NotBlank(message = "newPassword is required")
                @Size(min = 8, message = "password must be at least 8 characters")
                String newPassword) {
}
