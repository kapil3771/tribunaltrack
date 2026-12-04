package com.tribunaltrack.identity.domain.model;

import com.tribunaltrack.identity.domain.vo.TokenHash;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.Objects;

/**
 * RefreshToken aggregate (Blueprint §2 Identity owns {@code RefreshToken}; §4
 * {@code refresh_tokens} table, M:1 user; §9 rotating, hashed-at-rest,
 * revocable).
 *
 * <p>Only the {@link TokenHash} is stored — never the raw secret. A token is
 * usable only while it is neither revoked nor expired. Rotation revokes the
 * presented token and issues a successor (see the application layer); this
 * aggregate records the rotation link via {@code replacedByTokenHash} for audit
 * and reuse-detection. Framework-free.
 */
public final class RefreshToken {

    private final Long id;
    private final Long userId;
    private final TokenHash tokenHash;
    private final Instant issuedAt;
    private final Instant expiresAt;
    private boolean revoked;
    private Instant revokedAt;
    private TokenHash replacedByTokenHash;

    private RefreshToken(
            Long id,
            Long userId,
            TokenHash tokenHash,
            Instant issuedAt,
            Instant expiresAt,
            boolean revoked,
            Instant revokedAt,
            TokenHash replacedByTokenHash) {
        this.userId = Objects.requireNonNull(userId, "userId");
        this.tokenHash = Objects.requireNonNull(tokenHash, "tokenHash");
        this.issuedAt = Objects.requireNonNull(issuedAt, "issuedAt");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        if (expiresAt.isBefore(issuedAt)) {
            throw new ValidationException("Refresh token expiry must not precede issuance");
        }
        this.id = id;
        this.revoked = revoked;
        this.revokedAt = revokedAt;
        this.replacedByTokenHash = replacedByTokenHash;
    }

    /** Reconstitutes a persisted refresh token. */
    public static RefreshToken rehydrate(
            Long id,
            Long userId,
            TokenHash tokenHash,
            Instant issuedAt,
            Instant expiresAt,
            boolean revoked,
            Instant revokedAt,
            TokenHash replacedByTokenHash) {
        if (id == null) {
            throw new ValidationException("Persisted refresh token requires an id");
        }
        return new RefreshToken(
                id, userId, tokenHash, issuedAt, expiresAt, revoked, revokedAt, replacedByTokenHash);
    }

    /** Issues a new, active refresh token for a user. */
    public static RefreshToken issue(
            Long userId, TokenHash tokenHash, Instant issuedAt, Instant expiresAt) {
        return new RefreshToken(
                null, userId, tokenHash, issuedAt, expiresAt, false, null, null);
    }

    /** Whether this token can currently be exchanged (not revoked, not expired). */
    public boolean isActive(Instant now) {
        return !revoked && !isExpired(now);
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    /** Revokes this token (logout or reuse detection). Idempotent. */
    public void revoke(Instant when) {
        if (!revoked) {
            this.revoked = true;
            this.revokedAt = Objects.requireNonNull(when, "when");
        }
    }

    /** Revokes this token as part of rotation, linking to its successor. */
    public void rotateTo(TokenHash successor, Instant when) {
        revoke(when);
        this.replacedByTokenHash = Objects.requireNonNull(successor, "successor");
    }

    public Long id() {
        return id;
    }

    public Long userId() {
        return userId;
    }

    public TokenHash tokenHash() {
        return tokenHash;
    }

    public Instant issuedAt() {
        return issuedAt;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public boolean isRevoked() {
        return revoked;
    }

    public Instant revokedAt() {
        return revokedAt;
    }

    public TokenHash replacedByTokenHash() {
        return replacedByTokenHash;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof RefreshToken that && tokenHash.equals(that.tokenHash);
    }

    @Override
    public int hashCode() {
        return tokenHash.hashCode();
    }

    @Override
    public String toString() {
        return "RefreshToken[user=" + userId + ", expiresAt=" + expiresAt + "]";
    }
}
