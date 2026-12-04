package com.tribunaltrack.procedural.domain.model;

import com.tribunaltrack.shared.exception.ValidationException;
import java.time.LocalDate;

/** Shared field guards for the procedural domain models (framework-free). */
final class ProceduralValidation {

    private ProceduralValidation() {
    }

    static LocalDate requireDate(LocalDate value, String label) {
        if (value == null) {
            throw new ValidationException(label + " is required");
        }
        return value;
    }

    static String requireText(String value, String label, int max) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + " is required");
        }
        return bound(value.trim(), label, max);
    }

    static String optional(String value, int max, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return bound(value.trim(), label, max);
    }

    static String bound(String value, String label, int max) {
        if (value.length() > max) {
            throw new ValidationException(label + " must not exceed " + max + " characters");
        }
        return value;
    }
}
