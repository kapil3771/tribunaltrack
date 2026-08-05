package com.tribunaltrack.caseregistry.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;

/**
 * Vehicle registration number value object (DD Vehicle domain
 * {@code Vehicle.RegistrationNo}, Form I item 8). Normalised to upper-case with
 * separators stripped so the per-case uniqueness constraint (Blueprint §4
 * {@code vehicles.registration_no per case}) is applied consistently.
 *
 * <p>The FAR may record an unregistered/unknown offending vehicle, so callers
 * that legitimately lack a number simply omit the {@link com.tribunaltrack.caseregistry.domain.model.Vehicle}
 * registration; this VO is only constructed when a value is present.
 */
public final class RegistrationNumber {

    private static final int MAX = 20;

    private final String value;

    private RegistrationNumber(String value) {
        this.value = value;
    }

    public static RegistrationNumber of(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Registration number must not be blank");
        }
        String normalised = raw.trim().toUpperCase().replaceAll("[\\s-]", "");
        if (normalised.length() > MAX) {
            throw new ValidationException(
                    "Registration number must not exceed " + MAX + " characters");
        }
        if (!normalised.matches("^[A-Z0-9]+$")) {
            throw new ValidationException("Registration number must be alphanumeric");
        }
        return new RegistrationNumber(normalised);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof RegistrationNumber that && value.equals(that.value);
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
