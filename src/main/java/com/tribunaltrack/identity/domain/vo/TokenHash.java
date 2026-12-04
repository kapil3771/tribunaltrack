package com.tribunaltrack.identity.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;

/**
 * Opaque hash of a refresh-token secret (Blueprint §9: refresh tokens hashed at
 * rest; §4 {@code refresh_tokens.token_hash} unique).
 *
 * <p>The raw token is returned to the client once and never stored; only this
 * hash is persisted, so a database compromise cannot yield usable tokens.
 * Hashing is an infra concern; this VO only guarantees a non-blank hash.
 */
public final class TokenHash {

    private final String value;

    private TokenHash(String value) {
        this.value = value;
    }

    public static TokenHash ofHash(String hash) {
        if (hash == null || hash.isBlank()) {
            throw new ValidationException("Token hash must not be blank");
        }
        return new TokenHash(hash);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof TokenHash that && value.equals(that.value);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(value);
    }

    @Override
    public String toString() {
        return "TokenHash[protected]";
    }
}
