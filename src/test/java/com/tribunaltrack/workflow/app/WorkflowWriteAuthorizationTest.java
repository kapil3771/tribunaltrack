package com.tribunaltrack.workflow.app;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.support.TestPrincipals;
import com.tribunaltrack.workflow.domain.model.ExtensionRequest;
import com.tribunaltrack.workflow.domain.model.StatutoryDeadline;
import com.tribunaltrack.workflow.domain.repository.ComplianceLogRepository;
import com.tribunaltrack.workflow.domain.repository.ExtensionRequestRepository;
import com.tribunaltrack.workflow.domain.repository.StatutoryDeadlineRepository;
import com.tribunaltrack.workflow.domain.vo.DeadlineBasis;
import com.tribunaltrack.workflow.domain.vo.DelayStatus;
import com.tribunaltrack.workflow.domain.vo.ExtensionStatus;
import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Record-scoped authorization tests for workflow *writes* (Patch C1):
 * extension requests, milestone recording, and extension decisions must
 * authorize against the owning case via {@link CaseAccessService}, while the
 * principal-less system path ({@link DeadlineQueryService#complete}) stays
 * functional.
 */
class WorkflowWriteAuthorizationTest {

    private final InMemoryCaseRepository cases = new InMemoryCaseRepository();
    private ExtensionRequestRepository requests;
    private StatutoryDeadlineRepository deadlines;
    private ComplianceLogRepository logs;
    private CaseAccessService access;
    private ExtensionService extensions;
    private ComplianceService compliance;

    private Case caseA;
    private Case caseB;
    private StatutoryDeadline deadlineOfA;
    private StatutoryDeadline deadlineOfB;

    @BeforeEach
    void setUp() {
        TestPrincipals.authenticate("alice", "IO");
        caseA = cases.save(Case.register(
                FirIdentifier.of("A/2024", LocalDate.now(), "PS-A", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));

        TestPrincipals.authenticate("bob", "IO");
        caseB = cases.save(Case.register(
                FirIdentifier.of("B/2024", LocalDate.now(), "PS-B", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));

        access = new CaseAccessService(cases);
        requests = mock(ExtensionRequestRepository.class);
        deadlines = mock(StatutoryDeadlineRepository.class);
        logs = mock(ComplianceLogRepository.class);
        when(requests.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(deadlines.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(logs.save(any())).thenAnswer(inv -> inv.getArgument(0));

        deadlineOfA = StatutoryDeadline.rehydrate(
                4L, caseA.id(), MilestoneType.IAR, DeadlineBasis.ACCIDENT_DATE, "Para 6",
                LocalDate.now(), LocalDate.now().plusDays(2), null, DelayStatus.PENDING);
        deadlineOfB = StatutoryDeadline.rehydrate(
                14L, caseB.id(), MilestoneType.IAR, DeadlineBasis.ACCIDENT_DATE, "Para 6",
                LocalDate.now(), LocalDate.now().plusDays(2), null, DelayStatus.PENDING);
        when(deadlines.findById(4L)).thenReturn(Optional.of(deadlineOfA));
        when(deadlines.findById(14L)).thenReturn(Optional.of(deadlineOfB));

        extensions = new ExtensionService(requests, deadlines, access);
        compliance = new ComplianceService(logs, access);
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    @Test
    void ownerCanRequestExtensionAndRecordMilestone() {
        TestPrincipals.authenticate("alice", "IO");

        ExtensionRequest saved = extensions.request(
                caseA.id(), 4L, LocalDate.now().plusDays(5), "medical grounds", 2L);
        assertNotNull(saved);
        verify(requests).save(any());

        assertNotNull(compliance.record(caseA.id(), MilestoneType.CLAIMANT_RESPONSE, "accepted"));
        verify(logs).save(any());
    }

    @Test
    void nonOwnerCannotRequestExtensionOrRecordMilestone() {
        TestPrincipals.authenticate("alice", "IO");

        assertThrows(AuthorizationException.class,
                () -> extensions.request(caseB.id(), 14L, LocalDate.now().plusDays(5), "x", 2L));
        assertThrows(AuthorizationException.class,
                () -> compliance.record(caseB.id(), MilestoneType.CLAIMANT_RESPONSE, "x"));

        verify(requests, never()).save(any());
        verify(logs, never()).save(any());
    }

    @Test
    void crossCaseDeadlineMismatchCannotAuthorizeWrite() {
        TestPrincipals.authenticate("alice", "IO");

        // Own case id, foreign deadline id → relationship rejected, nothing persisted.
        assertThrows(ValidationException.class,
                () -> extensions.request(caseA.id(), 14L, LocalDate.now().plusDays(5), "x", 2L));
        // Foreign case id, own deadline id → relationship rejected, nothing persisted.
        assertThrows(ValidationException.class,
                () -> extensions.request(caseB.id(), 4L, LocalDate.now().plusDays(5), "x", 2L));

        verify(requests, never()).save(any());
    }

    @Test
    void extensionDecisionDeniesNonOwnerWithoutPersisting() {
        ExtensionRequest requestOfB = pendingRequestOfB();
        when(requests.findById(5L)).thenReturn(Optional.of(requestOfB));

        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class, () -> extensions.decide(5L, true, "granted", 3L));

        verify(requests, never()).save(any());
        verify(deadlines, never()).save(any());
    }

    @Test
    void extensionDecisionAllowsOwnerAndOversight() {
        when(requests.findById(5L)).thenReturn(Optional.of(pendingRequestOfB()));
        TestPrincipals.authenticate("bob", "IO");
        assertDoesNotThrow(() -> extensions.decide(5L, true, "granted", 3L));
        verify(deadlines).save(any());

        when(requests.findById(6L)).thenReturn(Optional.of(pendingRequestOfA()));
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertDoesNotThrow(() -> extensions.decide(6L, false, "refused", 3L));
    }

    @Test
    void complianceRecordWithoutPrincipalIsDenied() {
        TestPrincipals.clear();
        assertThrows(AuthorizationException.class,
                () -> compliance.record(caseA.id(), MilestoneType.CLAIMANT_RESPONSE, "x"));
        verify(logs, never()).save(any());
    }

    @Test
    void systemDeadlineCompletionWorksWithoutPrincipal() {
        TestPrincipals.clear();
        StatutoryDeadline darOfA = StatutoryDeadline.rehydrate(
                24L, caseA.id(), MilestoneType.DAR, DeadlineBasis.ACCIDENT_DATE, "Para 12",
                LocalDate.now(), LocalDate.now().plusDays(30), null, DelayStatus.PENDING);
        when(deadlines.findByCaseIdAndMilestone(caseA.id(), MilestoneType.DAR))
                .thenReturn(Optional.of(darOfA));

        DeadlineQueryService systemPath = new DeadlineQueryService(deadlines, logs, access);
        assertDoesNotThrow(() -> systemPath.complete(caseA.id(), MilestoneType.DAR, LocalDate.now()));
        verify(logs).save(any());
    }

    private ExtensionRequest pendingRequestOfB() {
        return ExtensionRequest.rehydrate(
                5L, caseB.id(), 14L, MilestoneType.IAR, LocalDate.now().plusDays(5),
                "medical grounds", 2L, Instant.now(), ExtensionStatus.PENDING, null, null, null);
    }

    private ExtensionRequest pendingRequestOfA() {
        return ExtensionRequest.rehydrate(
                6L, caseA.id(), 4L, MilestoneType.IAR, LocalDate.now().plusDays(5),
                "medical grounds", 2L, Instant.now(), ExtensionStatus.PENDING, null, null, null);
    }
}
