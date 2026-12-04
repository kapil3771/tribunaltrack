package com.tribunaltrack.caseregistry.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;

/**
 * The role a {@link com.tribunaltrack.caseregistry.domain.model.Person} plays on a
 * case (Blueprint §2 "party specializations"; §4 {@code case_stakeholders}
 * (case_id, person_id, role) M:N). Enumerates the DD party specialization domains
 * (Driver, Owner, Victim, Claimant, Legal Representative, Minor Child, Witness,
 * Informant/Investigating Officer). A single person may hold several roles on one
 * case (e.g. owner-cum-driver), which the junction's composite key permits.
 */
public enum StakeholderRole {
    DRIVER,
    OWNER,
    VICTIM,
    CLAIMANT,
    LEGAL_REPRESENTATIVE,
    MINOR_CHILD,
    WITNESS,
    INFORMANT,
    INVESTIGATING_OFFICER;

    /** Parses a role name case-insensitively, rejecting unknown values. */
    public static StakeholderRole from(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Stakeholder role must not be blank");
        }
        try {
            return StakeholderRole.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ValidationException("Unknown stakeholder role: " + raw);
        }
    }
}
