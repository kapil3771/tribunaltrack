package com.tribunaltrack.identity.domain.repository;

import com.tribunaltrack.identity.domain.model.RefreshToken;
import com.tribunaltrack.identity.domain.vo.TokenHash;
import java.time.Instant;
import java.util.Optional;

/**
 * Repository port for the {@link RefreshToken} aggregate (Blueprint §14).
 * Framework-free.
 */
public interface RefreshTokenRepository {

    RefreshToken save(RefreshToken token);

    Optional<RefreshToken> findByTokenHash(TokenHash tokenHash);

    /** Revokes every active token for a user (logout-all / compromise). */
    int revokeAllForUser(Long userId, Instant when);

    /** Purges tokens whose expiry is at or before the cutoff. */
    int deleteExpired(Instant cutoff);
}
