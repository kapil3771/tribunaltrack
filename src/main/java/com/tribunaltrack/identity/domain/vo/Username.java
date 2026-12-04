package com.tribunaltrack.identity.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Login identifier value object (Blueprint §4 {@code users.username} unique).
 *
 * <p>Normalised to lower-case so uniqueness is case-insensitive. Framework-free;
 * validation invariants live here per Blueprint §12 (Domain / VO invariants).
 */
public final class Username {

    private static final Pattern VALID = Pattern.compile("^[a-z0-9](?:[a-z0-9._-]{1,62}[a-z0-9])$");

    private final String value;

    private Username(String value) {
        this.value = value;
    }

    /** Parses and normalises a raw username, rejecting malformed input. */
    public static Username of(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Username must not be blank");
        }
        String normalised = raw.trim().toLowerCase();
        if (!VALID.matcher(normalised).matches()) {
            throw new ValidationException(
                    "Username must be 3-64 chars: letters, digits, dot, underscore or hyphen");
        }
        return new Username(normalised);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Username username && value.equals(username.value);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
