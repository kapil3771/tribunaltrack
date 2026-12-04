package com.tribunaltrack.caseregistry.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;

/**
 * Basis relied on to close a Tribunal matter (Decision D,
 * docs/decisions/MACT_POST_AWARD_LIFECYCLE.md; Annexure XIII clause 38(3)).
 * Closure is a reasoned, evidenced action, never an automatic side effect of
 * another status change.
 */
public enum ClosureBasis {
    /** Compliance with the award has been verified. */
    COMPLIANCE_COMPLETED,
    /** The award is stayed on appeal; the matter is closed with liberty to revive. */
    STAYED_ON_APPEAL;

    /** Parses a basis name case-insensitively, rejecting unknown values. */
    public static ClosureBasis from(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Closure basis is required");
        }
        try {
            return ClosureBasis.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ValidationException("Unknown closure basis: " + raw);
        }
    }
}
