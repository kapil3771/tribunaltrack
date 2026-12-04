package com.tribunaltrack.documents.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;

/**
 * Prototype access-control scope for a document (Patch E3). These are software
 * visibility categories, deliberately <em>not</em> presented as statutory
 * classifications. The default is the restrictive
 * {@link #OWNER_OVERSIGHT_ONLY} so legacy and unclassified documents stay with
 * the case creator and oversight roles.
 */
public enum DocumentVisibility {
    /** Case creator plus {@code ADMIN}/{@code TRIBUNAL_CLERK} only. */
    OWNER_OVERSIGHT_ONLY,
    /** Any active, role-matching participant explicitly assigned to the case. */
    ASSIGNED_CASE_PARTICIPANTS,
    /** Only an insurer actively assigned to the document's exact policy. */
    ASSIGNED_INSURER_POLICY;

    public static DocumentVisibility parse(String value) {
        try {
            return valueOf(value == null ? "" : value.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("Unsupported document visibility: " + value);
        }
    }

    public boolean isPolicyScoped() {
        return this == ASSIGNED_INSURER_POLICY;
    }
}
