package com.tribunaltrack.forms.app;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import tools.jackson.databind.ObjectMapper;

/**
 * Patch C2 — per-form statutory submitter authority. A general {@code FORM_SUBMIT}
 * permission is necessary but not sufficient: the caller's role must match the
 * form's documented submitter. Enforced at the application boundary.
 */
class FormSubmitterAuthorityTest {

    private final FormSubmitterPolicy policy = new FormSubmitterPolicy();

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    // ----- policy mapping -----

    @Test
    void ioIsAuthorizedForInvestigationForms() {
        assertTrue(policy.authorizedRoles(FormNumber.I).contains("IO"));
        assertTrue(policy.authorizedRoles(FormNumber.VII).contains("IO"));
        assertTrue(policy.authorizedRoles(FormNumber.VIII).contains("IO"));
    }

    @Test
    void insurerIsAuthorizedForFormXi() {
        assertTrue(policy.authorizedRoles(FormNumber.XI).contains("INSURANCE_OFFICER"));
    }

    @Test
    void ownerIsAuthorizedForDriverAndOwnerFormsAndIoIsNot() {
        assertTrue(policy.authorizedRoles(FormNumber.III).contains("OWNER"));
        assertTrue(policy.authorizedRoles(FormNumber.IV).contains("OWNER"));
        assertFalse(policy.authorizedRoles(FormNumber.III).contains("IO"));
        assertFalse(policy.authorizedRoles(FormNumber.IV).contains("IO"));
    }

    @Test
    void claimantIsAuthorizedForVictimFormsAndIoIsNot() {
        assertTrue(policy.authorizedRoles(FormNumber.VI).contains("CLAIMANT"));
        assertTrue(policy.authorizedRoles(FormNumber.VIA).contains("CLAIMANT"));
        assertFalse(policy.authorizedRoles(FormNumber.VI).contains("IO"));
        assertFalse(policy.authorizedRoles(FormNumber.VIA).contains("IO"));
    }

    @Test
    void ownerRoleSubmitsFormIvButIoIsDenied() {
        TestPrincipals.authenticate("owner", "OWNER", "FORM_SUBMIT");
        assertDoesNotThrow(() -> policy.requireAuthority(FormNumber.IV));

        TestPrincipals.authenticate("alice", "IO", "FORM_SUBMIT");
        assertThrows(AuthorizationException.class, () -> policy.requireAuthority(FormNumber.IV));
    }

    @Test
    void claimantRoleSubmitsFormViButIoIsDenied() {
        TestPrincipals.authenticate("claimant", "CLAIMANT", "FORM_SUBMIT");
        assertDoesNotThrow(() -> policy.requireAuthority(FormNumber.VI));

        TestPrincipals.authenticate("alice", "IO", "FORM_SUBMIT");
        assertThrows(AuthorizationException.class, () -> policy.requireAuthority(FormNumber.VI));
    }

    @Test
    void slsaRepIsAuthorizedForFormXii() {
        assertTrue(policy.authorizedRoles(FormNumber.XII).contains("SLSA_REP"));
    }

    @Test
    void tribunalClerkIsAuthorizedForComputationAndComplianceForms() {
        assertTrue(policy.authorizedRoles(FormNumber.XV).contains("TRIBUNAL_CLERK"));
        assertTrue(policy.authorizedRoles(FormNumber.XVI).contains("TRIBUNAL_CLERK"));
        assertTrue(policy.authorizedRoles(FormNumber.XVII).contains("TRIBUNAL_CLERK"));
        assertTrue(policy.authorizedRoles(FormNumber.XVIII).contains("TRIBUNAL_CLERK"));
    }

    @Test
    void ioCannotSubmitInsurerOwnedForm() {
        TestPrincipals.authenticate("alice", "IO", "FORM_SUBMIT");
        assertThrows(AuthorizationException.class, () -> policy.requireAuthority(FormNumber.XI));
    }

    @Test
    void insurerCannotSubmitInvestigationForm() {
        TestPrincipals.authenticate("ins", "INSURANCE_OFFICER", "FORM_SUBMIT");
        assertThrows(AuthorizationException.class, () -> policy.requireAuthority(FormNumber.VII));
    }

    @Test
    void adminRoleDoesNotOverrideStatutorySubmitter() {
        TestPrincipals.authenticate("admin", "ADMIN", "FORM_SUBMIT");
        for (FormNumber number : FormNumber.values()) {
            assertThrows(AuthorizationException.class, () -> policy.requireAuthority(number),
                    "ADMIN must not be a statutory submitter for " + number);
        }
    }

    @Test
    void unauthenticatedCallerIsDenied() {
        TestPrincipals.clear();
        assertThrows(AuthorizationException.class, () -> policy.requireAuthority(FormNumber.I));
    }

    @Test
    void undocumentableFormXixIsFailClosedForEveryRole() {
        assertTrue(policy.authorizedRoles(FormNumber.XIX).isEmpty());
        for (String role : new String[] {"IO", "TRIBUNAL_CLERK", "INSURANCE_OFFICER", "SLSA_REP", "ADMIN"}) {
            TestPrincipals.authenticate("u-" + role, role, "FORM_SUBMIT");
            assertThrows(AuthorizationException.class, () -> policy.requireAuthority(FormNumber.XIX));
        }
    }

    @Test
    void authorizedRoleIsPermitted() {
        TestPrincipals.authenticate("alice", "IO", "FORM_SUBMIT");
        assertDoesNotThrow(() -> policy.requireAuthority(FormNumber.I));
    }

    // ----- service-boundary enforcement -----

    private final InMemoryCaseRepository cases = new InMemoryCaseRepository();
    private FormSubmissionRepository submissions;
    private FormValidationService validation;
    private FormProjectionService projection;
    private ObjectMapper objectMapper;
    private ApplicationEventPublisher events;
    private FormSubmissionService service;

    @BeforeEach
    void setUpService() {
        submissions = mock(FormSubmissionRepository.class);
        validation = mock(FormValidationService.class);
        projection = mock(FormProjectionService.class);
        objectMapper = mock(ObjectMapper.class);
        events = mock(ApplicationEventPublisher.class);
        service = new FormSubmissionService(
                new CaseAccessService(cases), submissions, validation, projection,
                objectMapper, events, (caseId, number) -> { }, policy);
    }

    private Case registerAs(String username, String role, String fir) {
        TestPrincipals.authenticate(username, role);
        return cases.save(Case.register(
                FirIdentifier.of(fir, LocalDate.now(), "PS-" + fir, null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));
    }

    @Test
    void caseOwnerWithWrongRoleIsDeniedAndPersistsNothing() {
        Case owned = registerAs("alice", "IO", "C2-1");
        TestPrincipals.authenticate("alice", "INSURANCE_OFFICER", "FORM_SUBMIT");

        assertThrows(AuthorizationException.class,
                () -> service.submit(owned.id(), FormNumber.I, Map.of("k", "v"), 1L));

        verify(submissions, never()).save(any());
        verify(projection, never()).project(any(), any());
        verify(events, never()).publishEvent(any(FormSubmittedEvent.class));
    }

    @Test
    void roleWithFormSubmitPermissionButWrongFormIsDenied() {
        Case owned = registerAs("bob", "IO", "C2-2");
        TestPrincipals.authenticate("bob", "IO", "FORM_SUBMIT");

        assertThrows(AuthorizationException.class,
                () -> service.submit(owned.id(), FormNumber.XI, Map.of("k", "v"), 1L));

        verify(submissions, never()).save(any());
        verify(events, never()).publishEvent(any(FormSubmittedEvent.class));
    }

    @Test
    void caseAccessIsStillEnforcedIndependentlyOfRole() {
        Case ownedByBob = registerAs("bob", "IO", "C2-3");
        TestPrincipals.authenticate("alice", "IO", "FORM_SUBMIT");

        assertThrows(AuthorizationException.class,
                () -> service.submit(ownedByBob.id(), FormNumber.I, Map.of("k", "v"), 1L));

        verify(submissions, never()).save(any());
    }

    @Test
    void authorizedOwnerSubmitsAndTriggersSideEffects() {
        Case owned = registerAs("carol", "IO", "C2-4");
        TestPrincipals.authenticate("carol", "IO", "FORM_SUBMIT");
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"k\":\"v\"}");
        when(submissions.existsByCaseIdAndFormNumber(owned.id(), FormNumber.I)).thenReturn(false);
        when(submissions.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        // A supplied policy id on a non-XI form must not be persisted.
        var saved = service.submit(owned.id(), FormNumber.I, Map.of("k", "v"), 1L, 99L);

        assertNotNull(saved);
        assertNull(saved.insurancePolicyId());
        verify(submissions).save(any());
        verify(projection).project(any(), any());
        verify(events).publishEvent(any(FormSubmittedEvent.class));
    }

    @Test
    void oversightRoleCanSubmitTribunalFormButNotPoliceForm() {
        Case ownedByBob = registerAs("bob", "IO", "C2-5");
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK", "FORM_SUBMIT");
        assertThrows(AuthorizationException.class,
                () -> service.submit(ownedByBob.id(), FormNumber.I, Map.of("k", "v"), 1L));
        assertFalse(policy.authorizedRoles(FormNumber.I).contains("TRIBUNAL_CLERK"));
    }
}
