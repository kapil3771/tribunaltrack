package com.tribunaltrack.desktop.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Mirrors the frozen backend closure/revival rules ({@code CaseClosureService}):
 * COMPLIANCE_COMPLETED requires COMPLIANCE_VERIFIED, STAYED_ON_APPEAL requires a post-award
 * status, and only a CLOSED case can be revived.
 */
class WorkflowClosuresTest {

    @Test
    void complianceVerifiedOffersBothBases() {
        assertEquals(List.of("COMPLIANCE_COMPLETED", "STAYED_ON_APPEAL"),
                WorkflowClosures.eligibleBases("COMPLIANCE_VERIFIED"));
    }

    @Test
    void postAwardStatesOfferOnlyStayOnAppeal() {
        assertEquals(List.of("STAYED_ON_APPEAL"), WorkflowClosures.eligibleBases("AWARDED"));
        assertEquals(List.of("STAYED_ON_APPEAL"), WorkflowClosures.eligibleBases("DISBURSEMENT_PENDING"));
    }

    @Test
    void closureIsNotOfferedFromEarlyOrClosedStates() {
        for (String status : List.of("DRAFT", "REGISTERED", "FAR_FILED", "INSURER_DECISION", "CLOSED")) {
            assertTrue(WorkflowClosures.eligibleBases(status).isEmpty(), status);
            assertFalse(WorkflowClosures.canClose(status), status);
        }
        assertTrue(WorkflowClosures.canClose("COMPLIANCE_VERIFIED"));
        assertFalse(WorkflowClosures.canClose(null));
    }

    @Test
    void revivalIsOfferedOnlyForClosedCases() {
        assertTrue(WorkflowClosures.canRevive("CLOSED"));
        assertTrue(WorkflowClosures.canRevive(" closed "));
        assertFalse(WorkflowClosures.canRevive("COMPLIANCE_VERIFIED"));
        assertFalse(WorkflowClosures.canRevive(null));
    }

    @Test
    void closureRequiresAKnownBasisAndEvidence() {
        assertNotNull(WorkflowClosures.closureError(null, "evidence", null));
        assertNotNull(WorkflowClosures.closureError("BOGUS", "evidence", null));
        assertNotNull(WorkflowClosures.closureError("COMPLIANCE_COMPLETED", "   ", null));
        assertNull(WorkflowClosures.closureError("COMPLIANCE_COMPLETED", "compliance report", null));
    }

    @Test
    void closureEnforcesFieldLengths() {
        assertNotNull(WorkflowClosures.closureError("STAYED_ON_APPEAL", "e".repeat(501), null));
        assertNotNull(WorkflowClosures.closureError("STAYED_ON_APPEAL", "order", "r".repeat(1001)));
        assertNull(WorkflowClosures.closureError("STAYED_ON_APPEAL", "order", "r".repeat(1000)));
    }

    @Test
    void revivalRequiresAnOrderReferenceWithinLength() {
        assertNotNull(WorkflowClosures.revivalError(null));
        assertNotNull(WorkflowClosures.revivalError("   "));
        assertNotNull(WorkflowClosures.revivalError("o".repeat(501)));
        assertNull(WorkflowClosures.revivalError("appeal order dated 2026-05-01"));
    }
}
