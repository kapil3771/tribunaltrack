package com.tribunaltrack.identity.app.port;

import com.tribunaltrack.identity.domain.vo.TokenHash;

/**
 * Port for minting and hashing refresh-token secrets (Blueprint §9: hashed at
 * rest — the raw value is returned to the client once and never stored).
 *
 * <p>Implementation lives in infra (secure random generator + SHA-256).
 */
public interface RefreshTokenFactory {

    /** A freshly generated refresh-token secret together with its stored hash. */
    record MintedRefreshToken(String rawValue, TokenHash hash) {
    }

    /** Generates a new high-entropy refresh-token secret and its hash. */
    MintedRefreshToken mint();

    /** Hashes a presented raw refresh-token secret for lookup/comparison. */
    TokenHash hash(String rawValue);
}
