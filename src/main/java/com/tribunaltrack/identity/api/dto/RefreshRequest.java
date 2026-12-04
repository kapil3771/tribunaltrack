package com.tribunaltrack.identity.api.dto;

import jakarta.validation.constraints.NotBlank;

/** Refresh / logout request carrying the raw refresh token (Blueprint §7 Auth). */
public record RefreshRequest(
        @NotBlank(message = "refreshToken is required") String refreshToken) {
}
