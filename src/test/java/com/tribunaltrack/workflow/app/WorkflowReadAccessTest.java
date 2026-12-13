package com.tribunaltrack.workflow.app;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.support.TestPrincipals;
import com.tribunaltrack.workflow.api.WorkflowController;
import com.tribunaltrack.workflow.domain.repository.ComplianceLogRepository;
import com.tribunaltrack.workflow.domain.repository.ExtensionRequestRepository;
import com.tribunaltrack.workflow.domain.repository.StatutoryDeadlineRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Record-scoped access tests for the workflow read endpoints (TT-CRIT-002
 * follow-up): deadlines, compliance history, extensions and the case-level
 * workflow view must not expose Case B's data to a principal that owns Case A.
 */
class WorkflowReadAccessTest {

    private static final Long OWNED_CASE = 1L;
    private static final Long OTHER_CASE = 2L;

    private StatutoryDeadlineRepository deadlines;
    private ComplianceLogRepository logs;
    private ExtensionRequestRepository requests;
    private CaseAccessService caseAccess;
    private DeadlineQueryService deadlineQueries;
    private ExtensionService extensions;
    private WorkflowController controller;

    @BeforeEach
    void setUp() {
        CaseRepository cases = mock(CaseRepository.class);
        Case ownedByBob = Case.rehydrate(
                OWNED_CASE, FirIdentifier.of("A/2024", LocalDate.now(), "PS-A", null),
                LocalDate.now(), null, null, null, CaseStatus.REGISTERED, "bob");
        when(cases.findById(OWNED_CASE)).thenReturn(Optional.of(ownedByBob));
        when(cases.findById(OTHER_CASE)).thenReturn(Optional.empty());

        caseAccess = new CaseAccessService(cases);
        deadlines = mock(StatutoryDeadlineRepository.class);
        logs = mock(ComplianceLogRepository.class);
        requests = mock(ExtensionRequestRepository.class);
        when(deadlines.findByCaseId(OWNED_CASE)).thenReturn(List.of());
        when(logs.findByCaseId(OWNED_CASE)).thenReturn(List.of());
        when(requests.findByCaseId(OWNED_CASE)).thenReturn(List.of());

        deadlineQueries = new DeadlineQueryService(deadlines, logs, caseAccess);
        extensions = new ExtensionService(requests, deadlines, caseAccess);
        controller = new WorkflowController(
                caseAccess,
                mock(WorkflowTransitionService.class),
                mock(CaseClosureService.class),
                deadlineQueries,
                new UrgencyTierService(),
                extensions,
                mock(ComplianceService.class));
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    @Test
    void ownerReadsDeadlinesAndComplianceHistory() {
        TestPrincipals.authenticate("bob", "IO");
        assertDoesNotThrow(() -> deadlineQueries.list(OWNED_CASE));
        assertDoesNotThrow(() -> deadlineQueries.history(OWNED_CASE));
    }

    @Test
    void nonOwnerIsDeniedDeadlinesAndComplianceHistory() {
        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class, () -> deadlineQueries.list(OWNED_CASE));
        assertThrows(AuthorizationException.class, () -> deadlineQueries.history(OWNED_CASE));
    }

    @Test
    void oversightRoleReadsAnyCase() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertDoesNotThrow(() -> deadlineQueries.list(OWNED_CASE));
        assertDoesNotThrow(() -> deadlineQueries.history(OWNED_CASE));
        assertDoesNotThrow(() -> extensions.list(OWNED_CASE));
    }

    @Test
    void nonOwnerIsDeniedExtensionReads() {
        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class, () -> extensions.list(OWNED_CASE));
    }

    @Test
    void workflowViewIsCrossCaseDenied() {
        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class, () -> controller.workflow(OWNED_CASE));

        TestPrincipals.authenticate("bob", "IO");
        assertNotNull(controller.workflow(OWNED_CASE));
    }

    @Test
    void unknownCaseIdIsNotFoundNotForbidden() {
        TestPrincipals.authenticate("alice", "IO");
        assertThrows(ResourceNotFoundException.class, () -> deadlineQueries.list(OTHER_CASE));
        assertThrows(ResourceNotFoundException.class, () -> extensions.list(OTHER_CASE));
        assertThrows(ResourceNotFoundException.class, () -> controller.workflow(OTHER_CASE));
    }
}
