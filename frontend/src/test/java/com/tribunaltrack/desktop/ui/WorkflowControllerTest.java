package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.workflow.dto.DeadlineRecord;
import com.tribunaltrack.desktop.api.workflow.dto.WorkflowStatusRecord;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Focused checks for the read-only formatting helpers used by the Workflow &amp; Deadlines view.
 * Null values render as an em dash so empty backend fields stay visually distinct from data.
 */
class WorkflowControllerTest {

    @Test
    void formatDateRendersIsoDateAndNullPlaceholder() {
        assertEquals("01 Mar 2026", WorkflowController.formatDate(LocalDate.of(2026, 3, 1)));
        assertEquals("—", WorkflowController.formatDate(null));
    }

    @Test
    void formatInstantRendersNullPlaceholder() {
        assertEquals("—", WorkflowController.formatInstant(null));
    }

    @Test
    void formatInstantRendersNonBlankTimestamp() {
        String rendered = WorkflowController.formatInstant(Instant.parse("2026-02-10T08:15:00Z"));

        assertEquals(true, rendered != null && !rendered.isBlank() && !rendered.equals("—"));
    }

    @Test
    void advancedStatusPrefersServerResult() {
        assertEquals("FAR_FILED",
                WorkflowController.advancedStatus(new WorkflowStatusRecord(7L, "FAR_FILED"), "REGISTERED"));
    }

    @Test
    void advancedStatusFallsBackWhenServerResultMissing() {
        assertEquals("FAR_FILED", WorkflowController.advancedStatus(null, "FAR_FILED"));
        assertEquals("FAR_FILED",
                WorkflowController.advancedStatus(new WorkflowStatusRecord(7L, "  "), "FAR_FILED"));
    }

    @Test
    void extensionRequestValidationRequiresADeadline() {
        assertEquals("Select a deadline to extend.",
                WorkflowController.validateExtensionRequest(null, LocalDate.now().plusDays(5), "why"));
    }

    @Test
    void extensionRequestValidationDelegatesToDeadlineDueDate() {
        DeadlineRecord deadline = new DeadlineRecord(4L, "IAR", "ACCIDENT_DATE", "ref",
                LocalDate.now().plusDays(3), LocalDate.now().plusDays(3), null, "PENDING", "RED");

        assertNull(WorkflowController.validateExtensionRequest(
                deadline, LocalDate.now().plusDays(5), "outside jurisdiction"));
        assertNotNull(WorkflowController.validateExtensionRequest(
                deadline, LocalDate.now().plusDays(3), "outside jurisdiction"));
    }

    @Test
    void extensionDecisionValidationRequiresAPendingRequest() {
        assertEquals("Select a pending extension request to decide.",
                WorkflowController.validateExtensionDecision("APPROVED", "granted"));
        assertEquals("Select a pending extension request to decide.",
                WorkflowController.validateExtensionDecision(null, "granted"));
    }

    @Test
    void extensionDecisionValidationRequiresAReason() {
        assertEquals("Enter the Tribunal decision reason.",
                WorkflowController.validateExtensionDecision("PENDING", "   "));
        assertNull(WorkflowController.validateExtensionDecision("PENDING", "granted"));
    }

    @Test
    void closureValidationRequiresBasisAndEvidence() {
        assertNotNull(WorkflowController.validateClosure(null, "evidence", null));
        assertNotNull(WorkflowController.validateClosure("COMPLIANCE_COMPLETED", "  ", null));
        assertNull(WorkflowController.validateClosure("COMPLIANCE_COMPLETED", "compliance report", "complied"));
    }

    @Test
    void revivalValidationRequiresAnOrderReference() {
        assertNotNull(WorkflowController.validateRevival(null));
        assertNotNull(WorkflowController.validateRevival("   "));
        assertNull(WorkflowController.validateRevival("appeal order dated 2026-05-01"));
    }
}
