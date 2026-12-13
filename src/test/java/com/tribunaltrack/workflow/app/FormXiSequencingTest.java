package com.tribunaltrack.workflow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseParticipantRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.forms.app.FormProjectionService;
import com.tribunaltrack.forms.app.FormSubmissionService;
import com.tribunaltrack.forms.app.FormSubmitterPolicy;
import com.tribunaltrack.forms.app.FormValidationService;
import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.FormLockedException;
import com.tribunaltrack.shared.exception.WorkflowGateException;
import com.tribunaltrack.support.TestPrincipals;
import com.tribunaltrack.workflow.domain.repository.ComplianceLogRepository;
import com.tribunaltrack.workflow.domain.repository.StatutoryDeadlineRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import tools.jackson.databind.ObjectMapper;

/**
 * Patch D/E0 — Form XI workflow sequencing combined with explicit insurer
 * assignment. The documented state machine is
 * {@code DAR_FILED -> TRIBUNAL_REVIEW -> INSURER_DECISION} (Blueprint §8), and
 * Form XI additionally requires the caller to be an insurer explicitly assigned
 * to the policy (Patch E0). Out-of-sequence or unassigned submissions are
 * rejected before persistence.
 */
class FormXiSequencingTest {

    private static final long PRINCIPAL_USER_ID = 1L;
    private static final long POLICY_ID = 5L;

    private final InMemoryCaseRepository cases = new InMemoryCaseRepository();
    private final InMemoryCaseParticipantRepository participants =
            new InMemoryCaseParticipantRepository();
    private final CaseAccessService caseAccess = new CaseAccessService(cases, participants);
    private final ComplianceLogRepository logs = mock(ComplianceLogRepository.class);
    private final FormSubmissionRepository submissions = mock(FormSubmissionRepository.class);
    private final FormValidationService validation = mock(FormValidationService.class);
    private final FormProjectionService projection = mock(FormProjectionService.class);
    private final ObjectMapper objectMapper = mock(ObjectMapper.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final DeadlineCalculationService calculations = mock(DeadlineCalculationService.class);
    private final StatutoryDeadlineRepository deadlines = mock(StatutoryDeadlineRepository.class);
    private final DeadlineQueryService queries = mock(DeadlineQueryService.class);

    private Long seededCase(CaseStatus status) {
        TestPrincipals.authenticate("ins", "INSURANCE_OFFICER");
        return cases.save(Case.rehydrate(
                (long) status.ordinal() + 1L,
                FirIdentifier.of("XI/" + status, LocalDate.now(), "PS-XI", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY, status, "ins")).id();
    }

    private void assign(Long caseId, ParticipantRole role, Long policyId) {
        participants.save(CaseParticipant.assign(
                caseId, PRINCIPAL_USER_ID, role, policyId, 2L, Instant.now()));
    }

    private FormSubmissionService service() {
        return new FormSubmissionService(caseAccess, submissions, validation, projection,
                objectMapper, events, new SubmissionGateService(submissions, logs, cases, mock(com.tribunaltrack.documents.domain.repository.CaseDocumentQueryPort.class)),
                new FormSubmitterPolicy());
    }

    @AfterEach
    void clearPrincipal() {
        TestPrincipals.clear();
    }

    @Test
    void validSequenceReachesInsurerDecision() {
        Long caseId = seededCase(CaseStatus.TRIBUNAL_REVIEW);
        WorkflowTransitionService transitions = new WorkflowTransitionService(
                cases, new SubmissionGateService(submissions, logs, cases, mock(com.tribunaltrack.documents.domain.repository.CaseDocumentQueryPort.class)), logs, events, caseAccess);
        WorkflowEventListener listener = new WorkflowEventListener(
                cases, calculations, deadlines, queries, transitions);

        listener.submitted(new FormSubmittedEvent(10L, caseId, FormNumber.XI));

        assertEquals(CaseStatus.INSURER_DECISION, cases.findById(caseId).orElseThrow().status());
    }

    @Test
    void outOfSequenceFormXiIsRejectedBeforePersist() {
        Long caseId = seededCase(CaseStatus.DAR_FILED);
        assign(caseId, ParticipantRole.INSURER, POLICY_ID);
        TestPrincipals.authenticate("ins", "INSURANCE_OFFICER");
        when(submissions.existsByCaseIdAndFormNumber(caseId, FormNumber.I)).thenReturn(true);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        assertThrows(WorkflowGateException.class,
                () -> service().submit(caseId, FormNumber.XI, Map.of("offer", "x"), PRINCIPAL_USER_ID, POLICY_ID));

        verify(submissions, never()).save(any());
        verify(projection, never()).project(any(), any());
        verify(events, never()).publishEvent(any(FormSubmittedEvent.class));
    }

    @Test
    void inSequenceFormXiIsPersistedAndFollowsWorkflow() {
        Long caseId = seededCase(CaseStatus.TRIBUNAL_REVIEW);
        assign(caseId, ParticipantRole.INSURER, POLICY_ID);
        TestPrincipals.authenticate("ins", "INSURANCE_OFFICER");
        when(submissions.existsByCaseIdAndFormNumber(caseId, FormNumber.I)).thenReturn(true);
        when(submissions.existsByCaseIdAndFormNumber(caseId, FormNumber.XI)).thenReturn(false);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(submissions.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var saved = service().submit(
                caseId, FormNumber.XI, Map.of("offer", "x"), PRINCIPAL_USER_ID, POLICY_ID);

        assertEquals(FormNumber.XI, saved.formNumber());
        assertEquals(POLICY_ID, saved.insurancePolicyId());
        verify(submissions).save(any());
        verify(events).publishEvent(any(FormSubmittedEvent.class));

        WorkflowTransitionService transitions = new WorkflowTransitionService(
                cases, new SubmissionGateService(submissions, logs, cases, mock(com.tribunaltrack.documents.domain.repository.CaseDocumentQueryPort.class)), logs, events, caseAccess);
        new WorkflowEventListener(cases, calculations, deadlines, queries, transitions)
                .submitted(new FormSubmittedEvent(saved.id(), caseId, FormNumber.XI));
        assertEquals(CaseStatus.INSURER_DECISION, cases.findById(caseId).orElseThrow().status());
    }

    @Test
    void unassignedInsurerCannotSubmitFormXi() {
        Long caseId = seededCase(CaseStatus.TRIBUNAL_REVIEW);
        TestPrincipals.authenticate("ins", "INSURANCE_OFFICER");

        assertThrows(AuthorizationException.class, () -> service().submit(
                caseId, FormNumber.XI, Map.of("offer", "x"), PRINCIPAL_USER_ID, POLICY_ID));

        verify(submissions, never()).save(any());
        verify(events, never()).publishEvent(any(FormSubmittedEvent.class));
    }

    @Test
    void insurerAssignedToDifferentPolicyCannotSubmitFormXi() {
        Long caseId = seededCase(CaseStatus.TRIBUNAL_REVIEW);
        assign(caseId, ParticipantRole.INSURER, POLICY_ID);
        TestPrincipals.authenticate("ins", "INSURANCE_OFFICER");

        assertThrows(AuthorizationException.class, () -> service().submit(
                caseId, FormNumber.XI, Map.of("offer", "x"), PRINCIPAL_USER_ID, POLICY_ID + 1));

        verify(submissions, never()).save(any());
    }

    @Test
    void formXiWithoutPolicyIdIsRejected() {
        Long caseId = seededCase(CaseStatus.TRIBUNAL_REVIEW);
        assign(caseId, ParticipantRole.INSURER, POLICY_ID);
        TestPrincipals.authenticate("ins", "INSURANCE_OFFICER");

        assertThrows(com.tribunaltrack.shared.exception.ValidationException.class, () -> service().submit(
                caseId, FormNumber.XI, Map.of("offer", "x"), PRINCIPAL_USER_ID, null));

        verify(submissions, never()).save(any());
    }

    @Test
    void duplicateFormXiStillReportsLockNotSequence() {
        Long caseId = seededCase(CaseStatus.INSURER_DECISION);
        assign(caseId, ParticipantRole.INSURER, POLICY_ID);
        TestPrincipals.authenticate("ins", "INSURANCE_OFFICER");
        when(submissions.existsByCaseIdAndFormNumber(caseId, FormNumber.I)).thenReturn(true);
        when(submissions.existsByCaseIdAndFormNumber(caseId, FormNumber.XI)).thenReturn(true);

        assertThrows(FormLockedException.class, () -> service().submit(
                caseId, FormNumber.XI, Map.of("offer", "x"), PRINCIPAL_USER_ID, POLICY_ID));
        verify(submissions, never()).save(any());
    }

    @Test
    void assignedSlsaRepCanSubmitFormXiiButUnassignedCannot() {
        Long caseId = seededCase(CaseStatus.TRIBUNAL_REVIEW);
        when(submissions.existsByCaseIdAndFormNumber(caseId, FormNumber.I)).thenReturn(true);
        when(submissions.existsByCaseIdAndFormNumber(caseId, FormNumber.XII)).thenReturn(false);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(submissions.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        TestPrincipals.authenticate("slsa", "SLSA_REP");
        assertThrows(AuthorizationException.class, () -> service().submit(
                caseId, FormNumber.XII, Map.of("k", "v"), PRINCIPAL_USER_ID));

        assign(caseId, ParticipantRole.SLSA, null);
        TestPrincipals.authenticate("slsa", "SLSA_REP");
        var saved = service().submit(caseId, FormNumber.XII, Map.of("k", "v"), PRINCIPAL_USER_ID);

        assertEquals(FormNumber.XII, saved.formNumber());
        verify(submissions).save(any());
    }
}
