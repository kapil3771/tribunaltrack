package com.tribunaltrack.identity.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;

/**
 * A password already hashed by an external password encoder (Blueprint §9:
 * password hashing). The domain never sees or stores plaintext.
 *
 * <p>Framework-free wrapper carrying the opaque hash string; hashing itself is
 * an application/infra concern (a {@code PasswordHasher} port). This VO only
 * guarantees a non-blank hash is stored.
 */
public final class HashedPassword {

    private final String value;

    private HashedPassword(String value) {
        this.value = value;
    }

    /** Wraps an already-computed password hash. */
    public static HashedPassword ofHash(String hash) {
        if (hash == null || hash.isBlank()) {
            throw new ValidationException("Password hash must not be blank");
        }
        return new HashedPassword(hash);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof HashedPassword that && value.equals(that.value);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(value);
    }

    @Override
    public String toString() {
        return "HashedPassword[protected]";
    }
}
