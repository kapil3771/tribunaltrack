package com.tribunaltrack.identity.app;

import java.time.Instant;

/**
 * The token bundle returned to a client on login or refresh (Blueprint §9:
 * access + rotating refresh token). The raw refresh value is transported once
 * and never persisted in plaintext.
 *
 * @param accessToken       signed RS256 access JWT
 * @param accessExpiresAt   access-token expiry
 * @param refreshToken      raw refresh-token secret (client stores it; server stores only its hash)
 * @param refreshExpiresAt  refresh-token expiry
 */
public record TokenPair(
        String accessToken, Instant accessExpiresAt, String refreshToken, Instant refreshExpiresAt) {
}
