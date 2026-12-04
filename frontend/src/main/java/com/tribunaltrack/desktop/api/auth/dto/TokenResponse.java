package com.tribunaltrack.desktop.api.auth.dto;

import java.time.Instant;

/**
 * Token bundle returned by {@code /api/v1/auth/login} and {@code /api/v1/auth/refresh}.
 * Field names mirror {@code com.tribunaltrack.identity.api.dto.TokenResponse} exactly.
 */
public record TokenResponse(
        String accessToken,
        String tokenType,
        Instant accessExpiresAt,
        String refreshToken,
        Instant refreshExpiresAt) {
}
