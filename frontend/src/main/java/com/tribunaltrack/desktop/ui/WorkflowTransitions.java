package com.tribunaltrack.desktop.ui;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Advisory legal-successor map for case workflow transitions, mirroring the frozen backend
 * state machine ({@code workflow.app.WorkflowTransitionService.LEGAL} and
 * {@code caseregistry.domain.vo.CaseStatus}). The backend is authoritative and re-validates
 * every transition; this only narrows the choices offered in the UI.
 *
 * <p>Mirrors the backend exactly: a linear chain from {@code DRAFT} to
 * {@code COMPLIANCE_VERIFIED}, a branch at {@code INSURER_DECISION} into
 * {@code CONSENT_AWARD}/{@code INQUIRY}, and <em>no</em> generic transition into {@code CLOSED}
 * (closure is a separate, evidenced operation). {@code COMPLIANCE_VERIFIED} and {@code CLOSED}
 * therefore have no successors. Kept free of JavaFX so it is directly unit-testable.
 */
public final class WorkflowTransitions {

    private static final Map<String, List<String>> SUCCESSORS = buildSuccessors();

    private WorkflowTransitions() {
    }

    /** Legal successor statuses for {@code currentStatus}, or an empty list when unknown/terminal. */
    public static List<String> successors(String currentStatus) {
        if (currentStatus == null || currentStatus.isBlank()) {
            return List.of();
        }
        return SUCCESSORS.getOrDefault(currentStatus.trim().toUpperCase(), List.of());
    }

    private static Map<String, List<String>> buildSuccessors() {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put("DRAFT", List.of("REGISTERED"));
        map.put("REGISTERED", List.of("FAR_FILED"));
        map.put("FAR_FILED", List.of("RIGHTS_DELIVERED"));
        map.put("RIGHTS_DELIVERED", List.of("FORMS_COLLECTED"));
        map.put("FORMS_COLLECTED", List.of("IAR_FILED"));
        map.put("IAR_FILED", List.of("VICTIM_FORMS_COLLECTED"));
        map.put("VICTIM_FORMS_COLLECTED", List.of("DAR_FILED"));
        map.put("DAR_FILED", List.of("TRIBUNAL_REVIEW"));
        map.put("TRIBUNAL_REVIEW", List.of("INSURER_DECISION"));
        map.put("INSURER_DECISION", List.of("CONSENT_AWARD", "INQUIRY"));
        map.put("CONSENT_AWARD", List.of("AWARDED"));
        map.put("INQUIRY", List.of("AWARDED"));
        map.put("AWARDED", List.of("DISBURSEMENT_PENDING"));
        map.put("DISBURSEMENT_PENDING", List.of("COMPLIANCE_VERIFIED"));
        map.put("COMPLIANCE_VERIFIED", List.of());
        map.put("CLOSED", List.of());
        return Map.copyOf(map);
    }
}
