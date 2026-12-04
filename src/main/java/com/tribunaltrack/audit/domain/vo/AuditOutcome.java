package com.tribunaltrack.audit.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;

/**
 * Whether the audited operation succeeded or failed (Blueprint §9: audit
 * captures success <em>and</em> failure).
 */
public enum AuditOutcome {
    SUCCESS,
    FAILURE;

    public static AuditOutcome parse(String value) {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Audit outcome is required");
        }
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException invalid) {
            throw new ValidationException("Unknown audit outcome: " + value);
        }
    }
}
