package com.tribunaltrack.workflow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.ClosureBasis;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.appeal.domain.repository.AppealRepository;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.exception.WorkflowGateException;
import com.tribunaltrack.workflow.domain.event.CaseClosedEvent;
import com.tribunaltrack.workflow.domain.event.CaseRevivedEvent;
import com.tribunaltrack.workflow.domain.event.CaseStatusChangedEvent;
import com.tribunaltrack.workflow.domain.repository.ComplianceLogRepository;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class CaseClosureServiceTest {

    private final CaseRepository cases = mock(CaseRepository.class);
    private final ComplianceLogRepository logs = mock(ComplianceLogRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final CaseAccessService access = mock(CaseAccessService.class);
    private final AppealRepository appeals = mock(AppealRepository.class);
    private final CaseClosureService service =
            new CaseClosureService(cases, logs, events, access, appeals);

    @BeforeEach
    void stubSave() {
        when(cases.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void complianceCompletedClosureRecordsBasisEvidenceAndPreClosureStatus() {
        when(access.requireCase(1L)).thenReturn(caseAt(CaseStatus.COMPLIANCE_VERIFIED));

        Case closed = service.close(
                1L, ClosureBasis.COMPLIANCE_COMPLETED, "compliance report", "complied");

        assertEquals(CaseStatus.CLOSED, closed.status());
        assertEquals(ClosureBasis.COMPLIANCE_COMPLETED, closed.closureBasis());
        assertEquals("compliance report", closed.closureEvidenceReference());
        assertEquals(CaseStatus.COMPLIANCE_VERIFIED, closed.statusBeforeClosure());
        verify(logs).save(any());
        verify(events).publishEvent(any(CaseStatusChangedEvent.class));
        verify(events).publishEvent(any(CaseClosedEvent.class));
    }

    @Test
    void stayedOnAppealClosureWorksBeforeDisbursement() {
        when(access.requireCase(1L)).thenReturn(caseAt(CaseStatus.DISBURSEMENT_PENDING));

        Case closed = service.close(1L, ClosureBasis.STAYED_ON_APPEAL, "stay order", null);

        assertEquals(CaseStatus.CLOSED, closed.status());
        assertEquals(CaseStatus.DISBURSEMENT_PENDING, closed.statusBeforeClosure());
        verify(events).publishEvent(any(CaseClosedEvent.class));
    }

    @Test
    void complianceCompletedClosureRejectedFromNonComplianceState() {
        when(access.requireCase(1L)).thenReturn(caseAt(CaseStatus.AWARDED));

        assertThrows(WorkflowGateException.class, () -> service.close(
                1L, ClosureBasis.COMPLIANCE_COMPLETED, "evidence", null));
        verify(cases, never()).save(any());
    }

    @Test
    void stayOnAppealClosureRejectedFromEarlyState() {
        when(access.requireCase(1L)).thenReturn(caseAt(CaseStatus.REGISTERED));

        assertThrows(WorkflowGateException.class, () -> service.close(
                1L, ClosureBasis.STAYED_ON_APPEAL, "stay order", null));
        verify(cases, never()).save(any());
    }

    @Test
    void closureWithoutEvidenceRejected() {
        when(access.requireCase(1L)).thenReturn(caseAt(CaseStatus.COMPLIANCE_VERIFIED));

        assertThrows(ValidationException.class, () -> service.close(
                1L, ClosureBasis.COMPLIANCE_COMPLETED, "   ", "reason"));
        verify(cases, never()).save(any());
    }

    @Test
    void reviveRestoresPreClosureStatusAndAudits() {
        Case entity = caseAt(CaseStatus.COMPLIANCE_VERIFIED);
        when(access.requireCase(1L)).thenReturn(entity);
        service.close(1L, ClosureBasis.COMPLIANCE_COMPLETED, "compliance report", null);

        Case revived = service.revive(1L, "appeal order dated 2026-05-01");

        assertEquals(CaseStatus.COMPLIANCE_VERIFIED, revived.status());
        assertEquals("appeal order dated 2026-05-01", revived.revivalOrderReference());
        verify(events).publishEvent(any(CaseRevivedEvent.class));
    }

    @Test
    void reviveNonClosedCaseRejected() {
        when(access.requireCase(1L)).thenReturn(caseAt(CaseStatus.COMPLIANCE_VERIFIED));

        assertThrows(WorkflowGateException.class, () -> service.revive(1L, "order"));
        verify(cases, never()).save(any());
    }

    @Test
    void reviveWithoutOrderReferenceRejected() {
        Case entity = caseAt(CaseStatus.COMPLIANCE_VERIFIED);
        entity.close(ClosureBasis.COMPLIANCE_COMPLETED, "evidence", null, Instant.now());
        when(access.requireCase(1L)).thenReturn(entity);

        assertThrows(ValidationException.class, () -> service.revive(1L, "  "));
    }

    @Test
    void closureDeniedWhenCaseAccessDenied() {
        when(access.requireCase(1L)).thenThrow(new AuthorizationException("denied"));

        assertThrows(AuthorizationException.class, () -> service.close(
                1L, ClosureBasis.COMPLIANCE_COMPLETED, "evidence", null));
        verify(cases, never()).save(any());
    }

    private Case caseAt(CaseStatus status) {
        return Case.rehydrate(
                1L,
                FirIdentifier.of("1", LocalDate.now(), "PS", "s"),
                LocalDate.now().minusDays(1),
                null,
                null,
                null,
                status);
    }
}
