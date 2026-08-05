package com.tribunaltrack.caseregistry.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;

/**
 * Person name value object (Blueprint §3 {@code PersonName}). Used by every party
 * specialization (Driver, Owner, Victim, Claimant, …) — DD Driver/Owner/Victim
 * domains "Name of the ...". Framework-free.
 */
public final class PersonName {

    private static final int MAX = 150;

    private final String value;

    private PersonName(String value) {
        this.value = value;
    }

    public static PersonName of(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Name must not be blank");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX) {
            throw new ValidationException("Name must not exceed " + MAX + " characters");
        }
        return new PersonName(trimmed);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof PersonName that && value.equals(that.value);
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
