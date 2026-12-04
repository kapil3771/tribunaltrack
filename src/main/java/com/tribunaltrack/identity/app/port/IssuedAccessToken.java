package com.tribunaltrack.identity.app.port;

import java.time.Instant;
import java.util.Set;

/**
 * An issued JWT access token and its metadata (Blueprint §9). Returned by
 * {@link AccessTokenService#issue} for relay to the client.
 *
 * @param value     the signed compact JWT
 * @param issuedAt  issuance instant
 * @param expiresAt expiry instant (§9: 15 minutes after issuance)
 */
public record IssuedAccessToken(String value, Instant issuedAt, Instant expiresAt) {
}
