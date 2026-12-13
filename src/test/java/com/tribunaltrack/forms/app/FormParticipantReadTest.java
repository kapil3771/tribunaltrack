package com.tribunaltrack.forms.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseParticipantRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.forms.domain.model.FormStatus;
import com.tribunaltrack.forms.domain.model.FormSubmission;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import tools.jackson.databind.ObjectMapper;

/**
 * Patch E1/E2 — participant form reads. A participant may read only the forms
 * their statutory role authors; Form XI reads are additionally scoped to the
 * stored insurance policy (legacy unscoped rows stay invisible). Out-of-scope
 * Form XI lookups are reported as not-found so existence is not disclosed.
 */
class FormParticipantReadTest {

    private static final long USER_ID = 1L;

    private InMemoryCaseRepository cases;
    private InMemoryCaseParticipantRepository participants;
    private CaseAccessService access;
    private FormSubmissionRepository submissions;
    private FormSubmissionService service;

    private Case caseA;
    private FormSubmission formI;
    private FormSubmission formXI;
    private FormSubmission formXII;
    private FormSubmission formXiOtherPolicy;
    private FormSubmission formXiLegacy;
    private FormSubmission formOfB;

    @BeforeEach
    void setUp() {
        cases = new InMemoryCaseRepository();
        participants = new InMemoryCaseParticipantRepository();
        access = new CaseAccessService(cases, participants);
        submissions = mock(FormSubmissionRepository.class);

        service = new FormSubmissionService(access, submissions, mock(FormValidationService.class),
                mock(FormProjectionService.class), mock(ObjectMapper.class),
                mock(ApplicationEventPublisher.class), (caseId, number) -> { }, new FormSubmitterPolicy());

        TestPrincipals.authenticate("io", "IO");
        caseA = cases.save(register("A/2024", "PS-A"));
        TestPrincipals.authenticate("io2", "IO");
        Case caseB = cases.save(register("B/2024", "PS-B"));

        formI = submission(1L, caseA.id(), FormNumber.I, null);
        formXI = submission(2L, caseA.id(), FormNumber.XI, 5L);
        formXII = submission(3L, caseA.id(), FormNumber.XII, null);
        formXiOtherPolicy = submission(5L, caseA.id(), FormNumber.XI, 6L);
        formXiLegacy = submission(6L, caseA.id(), FormNumber.XI, null);
        formOfB = submission(4L, caseB.id(), FormNumber.I, null);

        when(submissions.findById(1L)).thenReturn(Optional.of(formI));
        when(submissions.findById(2L)).thenReturn(Optional.of(formXI));
        when(submissions.findById(3L)).thenReturn(Optional.of(formXII));
        when(submissions.findById(5L)).thenReturn(Optional.of(formXiOtherPolicy));
        when(submissions.findById(6L)).thenReturn(Optional.of(formXiLegacy));
        when(submissions.findById(4L)).thenReturn(Optional.of(formOfB));
        when(submissions.findByCaseId(caseA.id()))
                .thenReturn(List.of(formI, formXI, formXII, formXiOtherPolicy, formXiLegacy));
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    private Case register(String fir, String ps) {
        return Case.register(FirIdentifier.of(fir, LocalDate.now(), ps, null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY);
    }

    private FormSubmission submission(Long id, Long caseId, FormNumber number, Long policyId) {
        return FormSubmission.rehydrate(id, caseId, number, "{}", 1L, Instant.now(),
                FormStatus.SUBMITTED, Instant.now(), 1L, policyId);
    }

    private void assign(Long caseId, ParticipantRole role, Long policyId) {
        participants.save(CaseParticipant.assign(caseId, USER_ID, role, policyId, 2L, Instant.now()));
    }

    @Test
    void assignedInsurerReadsOnlyItsPolicyFormXi() {
        assign(caseA.id(), ParticipantRole.INSURER, 5L);
        TestPrincipals.authenticateAs(USER_ID, "ins", "INSURANCE_OFFICER");

        assertEquals(formXI, service.get(2L));
        // The list must not leak other forms, another policy's Form XI, or the legacy row.
        assertEquals(List.of(formXI), service.list(caseA.id()));
    }

    @Test
    void assignedInsurerCannotReadAnotherPolicysFormXi() {
        assign(caseA.id(), ParticipantRole.INSURER, 5L);
        TestPrincipals.authenticateAs(USER_ID, "ins", "INSURANCE_OFFICER");

        // 404 (not 403) so the existence of another insurer's submission is not disclosed.
        assertThrows(ResourceNotFoundException.class, () -> service.get(5L));
        assertEquals(List.of(formXI), service.list(caseA.id()));
    }

    @Test
    void legacyUnscopedFormXiIsInvisibleToParticipants() {
        assign(caseA.id(), ParticipantRole.INSURER, 5L);
        TestPrincipals.authenticateAs(USER_ID, "ins", "INSURANCE_OFFICER");

        assertThrows(ResourceNotFoundException.class, () -> service.get(6L));
        assertEquals(List.of(formXI), service.list(caseA.id()));
    }

    @Test
    void assignedSlsaRepReadsOnlyFormXii() {
        assign(caseA.id(), ParticipantRole.SLSA, null);
        TestPrincipals.authenticateAs(USER_ID, "slsa", "SLSA_REP");

        assertEquals(formXII, service.get(3L));
        assertEquals(List.of(formXII), service.list(caseA.id()));
        assertThrows(AuthorizationException.class, () -> service.get(2L));
    }

    @Test
    void unassignedParticipantCannotReadForms() {
        TestPrincipals.authenticateAs(USER_ID, "ins", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> service.get(2L));
        assertThrows(AuthorizationException.class, () -> service.list(caseA.id()));
    }

    @Test
    void revokedParticipantIsDenied() {
        assign(caseA.id(), ParticipantRole.INSURER, 5L);
        participants.findByCaseId(caseA.id()).forEach(p -> {
            p.revoke(Instant.now());
            participants.save(p);
        });
        TestPrincipals.authenticateAs(USER_ID, "ins", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> service.get(2L));
        assertThrows(AuthorizationException.class, () -> service.list(caseA.id()));
    }

    @Test
    void participantCannotCrossIntoAnotherCaseForm() {
        assign(caseA.id(), ParticipantRole.INSURER, 5L);
        TestPrincipals.authenticateAs(USER_ID, "ins", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> service.get(4L));
    }

    @Test
    void ownerStillReadsAllForms() {
        TestPrincipals.authenticate("io", "IO");
        assertEquals(formI, service.get(1L));
        assertEquals(5, service.list(caseA.id()).size());
    }

    @Test
    void ownerAndClaimantReadOnlyTheirOwnPermittedSubmissions() {
        for (var role : List.of(ParticipantRole.OWNER, ParticipantRole.CLAIMANT)) {
            assign(caseA.id(), role, null);
            FormNumber number = role == ParticipantRole.OWNER ? FormNumber.IV : FormNumber.VI;
            var own = submission(20L, caseA.id(), number, null);
            var other = FormSubmission.rehydrate(21L, caseA.id(), number, "{}", 99L,
                    Instant.now(), FormStatus.SUBMITTED, Instant.now(), 1L, null);
            when(submissions.findById(20L)).thenReturn(Optional.of(own));
            when(submissions.findById(21L)).thenReturn(Optional.of(other));
            when(submissions.findByCaseId(caseA.id())).thenReturn(List.of(own, other, formI));
            TestPrincipals.authenticateAs(USER_ID, "participant", role.name());
            assertEquals(List.of(own), service.list(caseA.id()));
            assertEquals(own, service.get(20L));
            assertThrows(AuthorizationException.class, () -> service.get(21L));
            assertThrows(AuthorizationException.class, () -> service.get(1L));
            assertThrows(AuthorizationException.class, () -> service.get(4L));
        }
    }
}
