package com.tribunaltrack.caseregistry.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;

/**
 * The kind of statutory case participant an authenticated user may be assigned
 * as (Patch E0 access-control policy, not a legal classification).
 *
 * <p>{@code INSURER} assignments are scoped to a specific insurance policy on
 * the case. {@code SLSA}, {@code OWNER} and {@code CLAIMANT} assignments are
 * case-level. A participant link grants read access to that case only, and the
 * submission rights of the participant's own statutory forms; it never grants
 * registry, investigation, compensation or workflow mutation rights.
 */
public enum ParticipantRole {
    INSURER,
    SLSA,
    OWNER,
    CLAIMANT;

    /** Parses a role name case-insensitively, rejecting unknown values. */
    public static ParticipantRole from(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Participant role must not be blank");
        }
        try {
            return valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ValidationException("Unknown participant role: " + raw);
        }
    }
}
