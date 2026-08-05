package com.tribunaltrack.identity.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Role name (Blueprint §4 {@code roles.role_name} unique, §9 roles-as-data:
 * {@code IO}, {@code TRIBUNAL_CLERK}, {@code INSURANCE_OFFICER}, {@code SLSA_REP},
 * {@code ADMIN} + LP actors).
 *
 * <p>Upper snake convention; maps to a Spring authority {@code ROLE_<name>} in
 * the security layer. Framework-free.
 */
public final class RoleName {

    private static final Pattern VALID = Pattern.compile("^[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)*$");

    private final String value;

    private RoleName(String value) {
        this.value = value;
    }

    public static RoleName of(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Role name must not be blank");
        }
        String normalised = raw.trim().toUpperCase();
        if (!VALID.matcher(normalised).matches()) {
            throw new ValidationException("Role name must be upper snake case, e.g. TRIBUNAL_CLERK");
        }
        return new RoleName(normalised);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof RoleName that && value.equals(that.value);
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
