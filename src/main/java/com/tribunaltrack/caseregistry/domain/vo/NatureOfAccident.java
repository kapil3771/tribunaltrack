package com.tribunaltrack.caseregistry.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;

/**
 * Nature/outcome of the accident (DD Business Domain 2, item 5
 * {@code Accident.NatureOfAccident}). The FAR lists the options: Injury; Fatal;
 * Damage/loss of property; Any other loss/injury.
 */
public enum NatureOfAccident {
    INJURY("Injury"),
    FATAL("Fatal"),
    PROPERTY_DAMAGE("Damage/loss of property"),
    OTHER("Any other loss/injury");

    private final String label;

    NatureOfAccident(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Parses a nature name case-insensitively, rejecting unknown values. */
    public static NatureOfAccident from(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Nature of accident must not be blank");
        }
        try {
            return NatureOfAccident.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ValidationException("Unknown nature of accident: " + raw);
        }
    }
}
