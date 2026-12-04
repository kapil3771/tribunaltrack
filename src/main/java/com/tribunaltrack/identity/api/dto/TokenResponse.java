package com.tribunaltrack.identity.api.dto;

import com.tribunaltrack.identity.app.TokenPair;
import java.time.Instant;

/**
 * Token bundle returned on login/refresh (Blueprint §9). {@code tokenType} is
 * always {@code Bearer}.
 */
public record TokenResponse(
        String accessToken,
        String tokenType,
        Instant accessExpiresAt,
        String refreshToken,
        Instant refreshExpiresAt) {

    public static TokenResponse from(TokenPair pair) {
        return new TokenResponse(
                pair.accessToken(),
                "Bearer",
                pair.accessExpiresAt(),
                pair.refreshToken(),
                pair.refreshExpiresAt());
    }
}
