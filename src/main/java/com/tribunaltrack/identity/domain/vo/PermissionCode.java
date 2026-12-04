package com.tribunaltrack.identity.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Fine-grained permission code (Blueprint §4 {@code permissions.code} unique,
 * §9 method-level permission codes).
 *
 * <p>Convention: upper snake, {@code RESOURCE_ACTION} (e.g. {@code USER_CREATE},
 * {@code CASE_READ}). Framework-free.
 */
public final class PermissionCode {

    private static final Pattern VALID = Pattern.compile("^[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)*$");

    private final String value;

    private PermissionCode(String value) {
        this.value = value;
    }

    public static PermissionCode of(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Permission code must not be blank");
        }
        String normalised = raw.trim().toUpperCase();
        if (!VALID.matcher(normalised).matches()) {
            throw new ValidationException(
                    "Permission code must be upper snake case, e.g. USER_CREATE");
        }
        return new PermissionCode(normalised);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof PermissionCode that && value.equals(that.value);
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
