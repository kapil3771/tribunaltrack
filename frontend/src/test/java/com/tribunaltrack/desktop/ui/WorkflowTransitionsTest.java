package com.tribunaltrack.desktop.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Mirrors the frozen backend state machine ({@code WorkflowTransitionService.LEGAL}): a linear
 * chain, the {@code INSURER_DECISION} branch, and no generic transition into {@code CLOSED}.
 */
class WorkflowTransitionsTest {

    private static final List<String> ALL_STATUSES = List.of(
            "DRAFT", "REGISTERED", "FAR_FILED", "RIGHTS_DELIVERED", "FORMS_COLLECTED", "IAR_FILED",
            "VICTIM_FORMS_COLLECTED", "DAR_FILED", "TRIBUNAL_REVIEW", "INSURER_DECISION",
            "CONSENT_AWARD", "INQUIRY", "AWARDED", "DISBURSEMENT_PENDING", "COMPLIANCE_VERIFIED", "CLOSED");

    @Test
    void followsTheLinearChain() {
        assertEquals(List.of("REGISTERED"), WorkflowTransitions.successors("DRAFT"));
        assertEquals(List.of("FAR_FILED"), WorkflowTransitions.successors("REGISTERED"));
        assertEquals(List.of("RIGHTS_DELIVERED"), WorkflowTransitions.successors("FAR_FILED"));
        assertEquals(List.of("FORMS_COLLECTED"), WorkflowTransitions.successors("RIGHTS_DELIVERED"));
        assertEquals(List.of("IAR_FILED"), WorkflowTransitions.successors("FORMS_COLLECTED"));
        assertEquals(List.of("VICTIM_FORMS_COLLECTED"), WorkflowTransitions.successors("IAR_FILED"));
        assertEquals(List.of("DAR_FILED"), WorkflowTransitions.successors("VICTIM_FORMS_COLLECTED"));
        assertEquals(List.of("TRIBUNAL_REVIEW"), WorkflowTransitions.successors("DAR_FILED"));
        assertEquals(List.of("INSURER_DECISION"), WorkflowTransitions.successors("TRIBUNAL_REVIEW"));
    }

    @Test
    void insurerDecisionBranchesIntoConsentAwardOrInquiry() {
        assertEquals(List.of("CONSENT_AWARD", "INQUIRY"),
                WorkflowTransitions.successors("INSURER_DECISION"));
        assertEquals(List.of("AWARDED"), WorkflowTransitions.successors("CONSENT_AWARD"));
        assertEquals(List.of("AWARDED"), WorkflowTransitions.successors("INQUIRY"));
    }

    @Test
    void postAwardChainEndsAtComplianceVerified() {
        assertEquals(List.of("DISBURSEMENT_PENDING"), WorkflowTransitions.successors("AWARDED"));
        assertEquals(List.of("COMPLIANCE_VERIFIED"),
                WorkflowTransitions.successors("DISBURSEMENT_PENDING"));
        assertTrue(WorkflowTransitions.successors("COMPLIANCE_VERIFIED").isEmpty());
        assertTrue(WorkflowTransitions.successors("CLOSED").isEmpty());
    }

    @Test
    void neverOffersADirectTransitionIntoClosed() {
        for (String status : ALL_STATUSES) {
            assertFalse(WorkflowTransitions.successors(status).contains("CLOSED"),
                    status + " must not offer a generic transition into CLOSED");
        }
    }

    @Test
    void unknownOrBlankStatusHasNoSuccessors() {
        assertTrue(WorkflowTransitions.successors("BOGUS").isEmpty());
        assertTrue(WorkflowTransitions.successors(null).isEmpty());
        assertTrue(WorkflowTransitions.successors("   ").isEmpty());
    }

    @Test
    void lookupIsCaseInsensitiveAndTrimmed() {
        assertEquals(List.of("CONSENT_AWARD", "INQUIRY"),
                WorkflowTransitions.successors("  insurer_decision "));
    }
}
