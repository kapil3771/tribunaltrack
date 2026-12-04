package com.tribunaltrack.caseregistry.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;

/**
 * Case lifecycle status (Blueprint §3 {@code CaseStatus}; §4 {@code cases.current_status}
 * indexed). Case Registry owns only the <em>registration</em> portion of the
 * lifecycle: a case is born {@link #DRAFT} and becomes {@link #REGISTERED} once its
 * FIR identity and mandatory particulars are captured.
 *
 * <p>The full statutory state machine (FAR_FILED → … → CLOSED) and its transition
 * gates are owned by the Workflow &amp; Deadlines context (Blueprint §2 line
 * "Workflow" — {@code CaseStatus} state machine, §6 {@code WorkflowTransitionService}).
 * This enum intentionally does not encode those downstream states; it is the seed
 * value the workflow engine advances from.
 */
public enum CaseStatus {
    DRAFT,
    REGISTERED,
    FAR_FILED,
    RIGHTS_DELIVERED,
    FORMS_COLLECTED,
    IAR_FILED,
    VICTIM_FORMS_COLLECTED,
    DAR_FILED,
    TRIBUNAL_REVIEW,
    INSURER_DECISION,
    CONSENT_AWARD,
    INQUIRY,
    AWARDED,
    DISBURSEMENT_PENDING,
    COMPLIANCE_VERIFIED,
    CLOSED;

    /** Parses a status name case-insensitively, rejecting unknown values. */
    public static CaseStatus from(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Case status must not be blank");
        }
        try {
            return CaseStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ValidationException("Unknown case status: " + raw);
        }
    }
}
