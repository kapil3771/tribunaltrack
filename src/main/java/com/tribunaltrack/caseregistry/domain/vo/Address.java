package com.tribunaltrack.caseregistry.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;

/**
 * Postal address value object (Blueprint §3 {@code Address}). DD models party
 * addresses (Driver/Owner/Insurance "Address of ...") as free text, so this holds
 * a single normalised text block rather than structured lines. Framework-free.
 */
public final class Address {

    private static final int MAX = 500;

    private final String value;

    private Address(String value) {
        this.value = value;
    }

    /** Optional address; returns {@code null} for blank input. */
    public static Address of(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX) {
            throw new ValidationException("Address must not exceed " + MAX + " characters");
        }
        return new Address(trimmed);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Address that && value.equals(that.value);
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
