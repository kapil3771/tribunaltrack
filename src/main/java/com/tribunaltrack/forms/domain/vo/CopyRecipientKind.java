package com.tribunaltrack.forms.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;

/**
 * Whether a statutory copy is addressed to an authenticated internal user or to
 * an external party (victim, driver, owner, criminal court, CWC) that has no
 * platform account. An internal copy must name a user; an external copy must not.
 */
public enum CopyRecipientKind {
    INTERNAL_USER,
    EXTERNAL_PARTY;

    public static CopyRecipientKind from(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Copy recipient kind is required");
        }
        try {
            return valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("Unsupported copy recipient kind: " + raw);
        }
    }
}
