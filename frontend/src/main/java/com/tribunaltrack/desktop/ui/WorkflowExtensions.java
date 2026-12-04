package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.workflow.dto.DeadlineRecord;
import com.tribunaltrack.desktop.api.workflow.dto.ExtensionRecord;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Client-side rules for deadline extensions, mirroring the frozen backend extension contract:
 * {@code ExtensionRequest.request} (only IAR/DAR deadlines, justification required) and
 * {@code ExtensionRequest.decide} (decision reason required, only pending requests). The backend
 * remains authoritative and re-validates every request; these helpers only narrow and pre-check
 * the UI. Kept free of JavaFX so they are directly unit-testable.
 */
public final class WorkflowExtensions {

    /** Milestones the backend permits extensions for ({@code ExtensionRequest.request}). */
    private static final Set<String> EXTENDABLE_MILESTONES = Set.of("IAR", "DAR");

    private static final int JUSTIFICATION_MAX = 2000;

    private WorkflowExtensions() {
    }

    /**
     * Whether a deadline is eligible for a new extension request: the backend only permits IAR/DAR
     * deadlines, and a completed deadline can never be extended ({@code StatutoryDeadline.extendTo}),
     * so completed deadlines are excluded.
     */
    public static boolean isEligibleDeadline(DeadlineRecord deadline) {
        if (deadline == null || deadline.milestone() == null) {
            return false;
        }
        if (!EXTENDABLE_MILESTONES.contains(deadline.milestone().trim().toUpperCase(Locale.ROOT))) {
            return false;
        }
        return deadline.actualDate() == null;
    }

    /** The eligible deadlines from {@code deadlines}, preserving backend order. */
    public static List<DeadlineRecord> eligibleDeadlines(List<DeadlineRecord> deadlines) {
        if (deadlines == null) {
            return List.of();
        }
        return deadlines.stream().filter(WorkflowExtensions::isEligibleDeadline).toList();
    }

    /** Whether {@code status} is the still-decidable {@code PENDING} extension status. */
    public static boolean isPending(String status) {
        return status != null && "PENDING".equalsIgnoreCase(status.trim());
    }

    /** Whether the extension is still pending and therefore decidable. */
    public static boolean isPending(ExtensionRecord extension) {
        return extension != null && isPending(extension.status());
    }

    /**
     * Validation message for a new extension request, or {@code null} when acceptable. Mirrors the
     * backend: requested date required, after today (the backend {@code @Future} rule — retrospective
     * extensions are not supported) and after the current due date (service rule), plus a non-blank
     * justification of at most 2000 characters.
     */
    public static String requestError(LocalDate requestedDate, LocalDate currentDueDate,
                                      String justification) {
        if (requestedDate == null) {
            return "Choose the requested date.";
        }
        if (!requestedDate.isAfter(LocalDate.now())) {
            return "Requested date must be after today; retrospective extensions are not supported.";
        }
        if (currentDueDate != null && !requestedDate.isAfter(currentDueDate)) {
            return "Requested date must be after the current deadline of "
                    + WorkflowController.formatDate(currentDueDate) + ".";
        }
        if (justification == null || justification.isBlank()) {
            return "Enter a justification for the extension.";
        }
        if (justification.trim().length() > JUSTIFICATION_MAX) {
            return "Justification must be " + JUSTIFICATION_MAX + " characters or fewer.";
        }
        return null;
    }

    /**
     * Whether the request-extension action should be enabled: the principal must hold
     * {@code EXTENSION_REQUEST} and at least one deadline must be eligible. Independent of any
     * decision authority.
     */
    public static boolean canRequest(boolean hasRequestAuthority, List<DeadlineRecord> deadlines) {
        return hasRequestAuthority && !eligibleDeadlines(deadlines).isEmpty();
    }

    /**
     * Whether the decide-extension action should be enabled for the selected request: the
     * principal must hold {@code EXTENSION_DECIDE} and the request must still be {@code PENDING}.
     * Independent of any request authority.
     */
    public static boolean canDecide(boolean hasDecideAuthority, ExtensionRecord extension) {
        return hasDecideAuthority && isPending(extension);
    }

    /** Validation message for a decision reason, or {@code null} when acceptable. */
    public static String decisionError(String decisionReason) {
        if (decisionReason == null || decisionReason.isBlank()) {
            return "Enter the Tribunal decision reason.";
        }
        return null;
    }
}
