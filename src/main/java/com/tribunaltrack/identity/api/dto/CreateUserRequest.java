package com.tribunaltrack.identity.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Provisioning payload for a new user (Blueprint §7 Users POST). */
public record CreateUserRequest(
        @NotBlank(message = "username is required") String username,
        @NotBlank(message = "password is required")
                @Size(min = 8, message = "password must be at least 8 characters")
                String password,
        String displayName,
        @Email(message = "email must be well-formed") String email,
        @NotBlank(message = "role is required") String role) {
}
