package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.workflow.dto.DeadlineRecord;
import com.tribunaltrack.desktop.api.workflow.dto.ExtensionRecord;
import com.tribunaltrack.desktop.auth.AuthenticatedUser;
import com.tribunaltrack.desktop.auth.Capabilities;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Mirrors the frozen backend extension contract: only IAR/DAR deadlines may be extended, the
 * requested date must be after the current due date, and a decision needs a reason and may only
 * be recorded once (on a PENDING request).
 */
class WorkflowExtensionsTest {

    private static DeadlineRecord deadline(long id, String milestone, LocalDate dueDate, LocalDate actualDate) {
        return new DeadlineRecord(id, milestone, "ACCIDENT_DATE", "ref", dueDate, dueDate, actualDate,
                "PENDING", "RED");
    }

    private static ExtensionRecord extension(String status) {
        return new ExtensionRecord(5L, 7L, 4L, "IAR", LocalDate.now().plusDays(5), "why", 2L,
                Instant.now(), status, null, null, null);
    }

    @Test
    void onlyIarAndDarDeadlinesAreEligible() {
        assertTrue(WorkflowExtensions.isEligibleDeadline(deadline(1, "IAR", LocalDate.now(), null)));
        assertTrue(WorkflowExtensions.isEligibleDeadline(deadline(2, "DAR", LocalDate.now(), null)));
        assertFalse(WorkflowExtensions.isEligibleDeadline(deadline(3, "FAR", LocalDate.now(), null)));
        assertFalse(WorkflowExtensions.isEligibleDeadline(deadline(4, "RIGHTS_DELIVERED", LocalDate.now(), null)));
    }

    @Test
    void completedDeadlinesAreNotEligible() {
        assertFalse(WorkflowExtensions.isEligibleDeadline(deadline(1, "IAR", LocalDate.now(), LocalDate.now())));
    }

    @Test
    void eligibleDeadlinesFiltersAndPreservesOrder() {
        List<DeadlineRecord> all = List.of(
                deadline(1, "FAR", LocalDate.now(), null),
                deadline(2, "IAR", LocalDate.now(), null),
                deadline(3, "DAR", LocalDate.now(), LocalDate.now()),
                deadline(4, "DAR", LocalDate.now(), null));

        List<DeadlineRecord> eligible = WorkflowExtensions.eligibleDeadlines(all);

        assertEquals(List.of(2L, 4L), eligible.stream().map(DeadlineRecord::id).toList());
        assertTrue(WorkflowExtensions.eligibleDeadlines(null).isEmpty());
    }

    @Test
    void pendingDetectionIsCaseInsensitive() {
        assertTrue(WorkflowExtensions.isPending("PENDING"));
        assertTrue(WorkflowExtensions.isPending(" pending "));
        assertTrue(WorkflowExtensions.isPending(extension("PENDING")));
        assertFalse(WorkflowExtensions.isPending("APPROVED"));
        assertFalse(WorkflowExtensions.isPending("REFUSED"));
        assertFalse(WorkflowExtensions.isPending((String) null));
        assertFalse(WorkflowExtensions.isPending((ExtensionRecord) null));
    }

    @Test
    void requestRequiresAFutureDateAfterTheDeadline() {
        LocalDate due = LocalDate.now().plusDays(3);
        assertEquals("Choose the requested date.", WorkflowExtensions.requestError(null, due, "why"));
        assertEquals("Requested date must be after today; retrospective extensions are not supported.",
                WorkflowExtensions.requestError(LocalDate.now(), due, "why"));
        assertNotNull(WorkflowExtensions.requestError(LocalDate.now().plusDays(1), due, "why"));
        assertNull(WorkflowExtensions.requestError(due.plusDays(1), due, "why"));
    }

    @Test
    void requestRequiresAJustification() {
        LocalDate due = LocalDate.now().plusDays(3);
        assertNotNull(WorkflowExtensions.requestError(due.plusDays(1), due, "  "));
        assertNotNull(WorkflowExtensions.requestError(due.plusDays(1), due, null));
    }

    @Test
    void decisionRequiresAReason() {
        assertNotNull(WorkflowExtensions.decisionError(null));
        assertNotNull(WorkflowExtensions.decisionError("   "));
        assertNull(WorkflowExtensions.decisionError("granted"));
    }

    @Test
    void requestEnablementRequiresAuthorityAndAnEligibleDeadline() {
        List<DeadlineRecord> eligible = List.of(deadline(2, "IAR", LocalDate.now().plusDays(3), null));
        assertTrue(WorkflowExtensions.canRequest(true, eligible));
        assertFalse(WorkflowExtensions.canRequest(false, eligible));
        assertFalse(WorkflowExtensions.canRequest(true, List.of(deadline(1, "FAR", LocalDate.now(), null))));
        assertFalse(WorkflowExtensions.canRequest(true, List.of()));
    }

    @Test
    void decisionEnablementRequiresAuthorityAndAPendingRequest() {
        assertTrue(WorkflowExtensions.canDecide(true, extension("PENDING")));
        assertFalse(WorkflowExtensions.canDecide(false, extension("PENDING")));
        assertFalse(WorkflowExtensions.canDecide(true, extension("APPROVED")));
        assertFalse(WorkflowExtensions.canDecide(true, null));
    }

    @Test
    void clerkCanDecideAPendingExtensionWithoutRequestAuthority() {
        Capabilities clerk = Capabilities.of(new AuthenticatedUser(1L, "clerk", "TRIBUNAL_CLERK",
                java.util.Set.of("EXTENSION_READ", "EXTENSION_DECIDE")));

        assertTrue(WorkflowExtensions.canDecide(clerk.canDecideExtension(), extension("PENDING")));
        assertFalse(clerk.canRequestExtension());
    }

    @Test
    void ioCanRequestAnExtensionWithoutDecisionAuthority() {
        Capabilities io = Capabilities.of(new AuthenticatedUser(1L, "io", "IO",
                java.util.Set.of("EXTENSION_READ", "EXTENSION_REQUEST")));

        assertTrue(WorkflowExtensions.canRequest(io.canRequestExtension(),
                List.of(deadline(2, "IAR", LocalDate.now(), null))));
        assertFalse(io.canDecideExtension());
    }
}
