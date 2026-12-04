package com.tribunaltrack.caseregistry.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;

/**
 * Aadhaar reference value object (Blueprint §3 {@code AadhaarRef}). Stores a
 * 12-digit UIDAI number with the standard checksum-agnostic format check. Kept as
 * a value object so identity documents are validated once at the boundary.
 *
 * <p>Optional on most parties; construct only when a number is actually present.
 */
public final class AadhaarRef {

    private final String value;

    private AadhaarRef(String value) {
        this.value = value;
    }

    /** Parses a 12-digit Aadhaar, stripping spaces/hyphens used for grouping. */
    public static AadhaarRef of(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Aadhaar number must not be blank");
        }
        String digits = raw.replaceAll("[\\s-]", "");
        if (!digits.matches("^[2-9][0-9]{11}$")) {
            throw new ValidationException("Aadhaar must be 12 digits and not start with 0 or 1");
        }
        return new AadhaarRef(digits);
    }

    public String value() {
        return value;
    }

    /** Masked form for display/logging — reveals only the last four digits. */
    public String masked() {
        return "XXXX-XXXX-" + value.substring(8);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof AadhaarRef that && value.equals(that.value);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(value);
    }

    @Override
    public String toString() {
        return masked();
    }
}
