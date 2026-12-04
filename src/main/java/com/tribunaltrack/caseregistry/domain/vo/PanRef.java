package com.tribunaltrack.caseregistry.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;

/**
 * PAN reference value object (Blueprint §3 {@code PanRef}). Validates the Income
 * Tax PAN format: five letters, four digits, one letter. Framework-free; optional
 * on parties (used chiefly for claimants/owners in later compensation flows).
 */
public final class PanRef {

    private static final java.util.regex.Pattern PATTERN =
            java.util.regex.Pattern.compile("^[A-Z]{5}[0-9]{4}[A-Z]$");

    private final String value;

    private PanRef(String value) {
        this.value = value;
    }

    public static PanRef of(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("PAN must not be blank");
        }
        String normalised = raw.trim().toUpperCase();
        if (!PATTERN.matcher(normalised).matches()) {
            throw new ValidationException("PAN must match format AAAAA9999A");
        }
        return new PanRef(normalised);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof PanRef that && value.equals(that.value);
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
