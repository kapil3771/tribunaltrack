package com.tribunaltrack.identity.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Login credentials (Blueprint §7 {@code Auth POST(login)}). Field-presence
 * validation per §12 DTO layer; credential correctness is decided in the
 * service.
 */
public record LoginRequest(
        @NotBlank(message = "username is required") String username,
        @NotBlank(message = "password is required") String password) {
}
