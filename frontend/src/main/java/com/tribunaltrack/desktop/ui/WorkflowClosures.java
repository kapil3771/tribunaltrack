package com.tribunaltrack.desktop.ui;

import java.util.List;
import java.util.Locale;

/**
 * Client-side rules for case closure and revival, mirroring the frozen backend
 * {@code CaseClosureService} and {@code Case} aggregate. The backend remains authoritative and
 * re-validates every operation; these helpers only decide which action is applicable and
 * pre-check field requirements, so the UI never promises that a state the backend would reject
 * will be accepted. Kept free of JavaFX so it is directly unit-testable.
 *
 * <p>Closure bases: {@code COMPLIANCE_COMPLETED} requires {@code COMPLIANCE_VERIFIED};
 * {@code STAYED_ON_APPEAL} requires a post-award status ({@code AWARDED},
 * {@code DISBURSEMENT_PENDING} or {@code COMPLIANCE_VERIFIED}). Revival is offered only while the
 * case is {@code CLOSED} and restores the exact pre-closure status.
 */
public final class WorkflowClosures {

    public static final String COMPLIANCE_COMPLETED = "COMPLIANCE_COMPLETED";
    public static final String STAYED_ON_APPEAL = "STAYED_ON_APPEAL";

    /** Bases accepted by the backend, in enum declaration order. */
    private static final List<String> BASES = List.of(COMPLIANCE_COMPLETED, STAYED_ON_APPEAL);

    private static final int EVIDENCE_MAX = 500;
    private static final int REASON_MAX = 1000;
    private static final int ORDER_MAX = 500;

    private WorkflowClosures() {
    }

    /** All closure bases supported by the backend. */
    public static List<String> bases() {
        return BASES;
    }

    /** Bases applicable to {@code status}; empty when closure is not offered for that status. */
    public static List<String> eligibleBases(String status) {
        String normalised = normalise(status);
        if (normalised == null) {
            return List.of();
        }
        return switch (normalised) {
            case "COMPLIANCE_VERIFIED" -> List.of(COMPLIANCE_COMPLETED, STAYED_ON_APPEAL);
            case "AWARDED", "DISBURSEMENT_PENDING" -> List.of(STAYED_ON_APPEAL);
            default -> List.of();
        };
    }

    /** Whether the Close action is applicable in {@code status}. */
    public static boolean canClose(String status) {
        return !eligibleBases(status).isEmpty();
    }

    /** Whether the Revive action is applicable; only a closed case can be revived. */
    public static boolean canRevive(String status) {
        return "CLOSED".equals(normalise(status));
    }

    /** Validation message for a closure request, or {@code null} when acceptable. */
    public static String closureError(String basis, String evidenceReference, String reason) {
        if (basis == null || basis.isBlank()) {
            return "Select a closure basis.";
        }
        if (!BASES.contains(basis.trim().toUpperCase(Locale.ROOT))) {
            return "Unknown closure basis: " + basis;
        }
        if (evidenceReference == null || evidenceReference.isBlank()) {
            return "Enter the evidence or order reference relied on.";
        }
        if (evidenceReference.trim().length() > EVIDENCE_MAX) {
            return "Evidence or order reference must be " + EVIDENCE_MAX + " characters or fewer.";
        }
        if (reason != null && reason.trim().length() > REASON_MAX) {
            return "Reason must be " + REASON_MAX + " characters or fewer.";
        }
        return null;
    }

    /** Validation message for a revival request, or {@code null} when acceptable. */
    public static String revivalError(String orderReference) {
        if (orderReference == null || orderReference.isBlank()) {
            return "Enter the revival order reference.";
        }
        if (orderReference.trim().length() > ORDER_MAX) {
            return "Order reference must be " + ORDER_MAX + " characters or fewer.";
        }
        return null;
    }

    private static String normalise(String status) {
        return status == null || status.isBlank() ? null : status.trim().toUpperCase(Locale.ROOT);
    }
}
