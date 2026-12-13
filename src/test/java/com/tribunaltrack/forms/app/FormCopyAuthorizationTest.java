package com.tribunaltrack.forms.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseParticipantRepository;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.forms.app.support.InMemoryFormCopyRepository;
import com.tribunaltrack.forms.domain.model.FormStatus;
import com.tribunaltrack.forms.domain.model.FormSubmission;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository;
import com.tribunaltrack.forms.domain.vo.CopyRecipientKind;
import com.tribunaltrack.forms.domain.vo.CopyStatus;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Statutory form copies: routing is record-scoped, a copy is view-only, and a
 * copy never grants submit/edit rights or access to an unrelated case.
 */
class FormCopyAuthorizationTest {

    private static final long RECIPIENT = 55L;
    private static final long OTHER_USER = 66L;

    private InMemoryCaseRepository cases;
    private InMemoryCaseParticipantRepository participants;
    private InMemoryFormCopyRepository copies;
    private FormSubmissionRepository submissions;
    private FormCopyService service;
    private com.tribunaltrack.identity.domain.repository.UserRepository users;

    private Long caseAId;
    private Long caseBId;

    @BeforeEach
    void setUp() {
        cases = new InMemoryCaseRepository();
        participants = new InMemoryCaseParticipantRepository();
        copies = new InMemoryFormCopyRepository();
        submissions = mock(FormSubmissionRepository.class);
        users = mock(com.tribunaltrack.identity.domain.repository.UserRepository.class);
        service = new FormCopyService(submissions, copies,
                new CaseAccessService(cases, participants), cases, participants, users);

        TestPrincipals.authenticate("io", "IO");
        caseAId = cases.save(register("A/2024", "PS-A")).id();
        TestPrincipals.authenticate("io2", "IO");
        caseBId = cases.save(register("B/2024", "PS-B")).id();

        when(submissions.findById(1L)).thenReturn(Optional.of(submission(1L, caseAId, FormNumber.I)));
        when(submissions.findById(2L)).thenReturn(Optional.of(submission(2L, caseBId, FormNumber.I)));
        when(submissions.findById(3L)).thenReturn(Optional.of(submission(3L, caseAId, FormNumber.II)));
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    private Case register(String fir, String ps) {
        return Case.register(FirIdentifier.of(fir, LocalDate.now(), ps, null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY);
    }

    private FormSubmission submission(Long id, Long caseId, FormNumber number) {
        return FormSubmission.rehydrate(id, caseId, number, "{}", 1L, Instant.now(),
                FormStatus.SUBMITTED, Instant.now(), 1L, null);
    }

    @Test
    void caseCreatorCanRouteInternalCopyAndItIsDelivered() {
        TestPrincipals.authenticate("io", "IO");
        var saved = service.route(1L, CopyRecipientKind.INTERNAL_USER, RECIPIENT, "Insurer legal");

        assertTrue(saved.status() == CopyStatus.DELIVERED);
        assertEquals(RECIPIENT, saved.recipientUserId());
        assertEquals(caseAId, saved.caseId());
    }

    @Test
    void nonRecordScopedUserCannotRouteCopy() {
        // A different IO (not creator, not oversight) must not route copies.
        TestPrincipals.authenticate("io2", "IO");
        assertThrows(AuthorizationException.class,
                () -> service.route(1L, CopyRecipientKind.INTERNAL_USER, RECIPIENT, "self"));
    }

    @Test
    void strangerCannotListCopiesOfAnotherCase() {
        TestPrincipals.authenticate("io", "IO");
        service.route(1L, CopyRecipientKind.INTERNAL_USER, RECIPIENT, "Insurer legal");

        // A different authenticated user with no copy on the submission sees nothing.
        TestPrincipals.authenticateAs(OTHER_USER, "other", "IO");
        assertTrue(service.listForSubmission(1L).isEmpty());
    }

    @Test
    void recipientSeesOwnCopyButNotOtherRecipients() {
        TestPrincipals.authenticate("io", "IO");
        service.route(1L, CopyRecipientKind.INTERNAL_USER, RECIPIENT, "Insurer legal");
        service.route(1L, CopyRecipientKind.INTERNAL_USER, OTHER_USER, "SLSA");

        TestPrincipals.authenticateAs(RECIPIENT, "recipient", "INSURANCE_OFFICER");
        assertEquals(1, service.listForSubmission(1L).size());
        assertEquals(1, service.listForRecipient().size());
    }

    @Test
    void recipientInboxCarriesFormAndCaseMetadata() {
        TestPrincipals.authenticate("io", "IO");
        service.route(1L, CopyRecipientKind.INTERNAL_USER, RECIPIENT, "Insurer legal");

        TestPrincipals.authenticateAs(RECIPIENT, "recipient", "INSURANCE_OFFICER");
        var view = service.listForRecipient().get(0);

        assertEquals("I", view.formNumber());
        assertEquals("A/2024", view.caseReference());
        assertEquals(1L, view.submittedBy());
    }

    @Test
    void onlyNamedRecipientMayAcknowledge() {
        TestPrincipals.authenticate("io", "IO");
        var copy = service.route(1L, CopyRecipientKind.INTERNAL_USER, RECIPIENT, "Insurer legal");

        TestPrincipals.authenticateAs(OTHER_USER, "other", "IO");
        assertThrows(AuthorizationException.class, () -> service.acknowledge(copy.id()));

        TestPrincipals.authenticateAs(RECIPIENT, "recipient", "INSURANCE_OFFICER");
        var acked = service.acknowledge(copy.id());
        assertTrue(acked.status() == CopyStatus.ACKNOWLEDGED);
    }

    @Test
    void externalCopyIsRecordedWithoutAUser() {
        TestPrincipals.authenticate("io", "IO");
        var copy = service.route(1L, CopyRecipientKind.EXTERNAL_PARTY, null, "State Legal Services Authority");
        assertNull(copy.recipientUserId());
        assertTrue(copy.recipientKind() == CopyRecipientKind.EXTERNAL_PARTY);
    }

    @Test
    void duplicateRecipientIsRejected() {
        TestPrincipals.authenticate("io", "IO");
        service.route(1L, CopyRecipientKind.INTERNAL_USER, RECIPIENT, "Insurer legal");
        assertThrows(ValidationException.class,
                () -> service.route(1L, CopyRecipientKind.INTERNAL_USER, RECIPIENT, "Insurer legal"));
    }

    @Test
    void routingAnUnknownSubmissionIsNotFound() {
        TestPrincipals.authenticate("io", "IO");
        assertThrows(ResourceNotFoundException.class,
                () -> service.route(999L, CopyRecipientKind.INTERNAL_USER, RECIPIENT, "nobody"));
    }

    @Test
    void unauthenticatedCallerIsDenied() {
        TestPrincipals.clear();
        assertThrows(AuthorizationException.class, () -> service.listForRecipient());
    }

    @Test
    void namedRecipientMayDownloadTheCopyWithoutGeneralCaseAccess() {
        TestPrincipals.authenticate("io", "IO");
        var copy = service.route(1L, CopyRecipientKind.INTERNAL_USER, RECIPIENT, "Victim(s)");

        // No participant link and no oversight: the copy itself is the authorization.
        TestPrincipals.authenticateAs(RECIPIENT, "recipient", "CLAIMANT");
        var submission = service.authorizeCopyDownload(copy.id());

        assertEquals(1L, submission.id());
        assertEquals(FormNumber.I, submission.formNumber());
    }

    @Test
    void strangerCannotDownloadAnotherRecipientsCopy() {
        TestPrincipals.authenticate("io", "IO");
        var copy = service.route(1L, CopyRecipientKind.INTERNAL_USER, RECIPIENT, "Victim(s)");

        TestPrincipals.authenticateAs(OTHER_USER, "other", "CLAIMANT");
        assertThrows(AuthorizationException.class,
                () -> service.authorizeCopyDownload(copy.id()));
    }

    @Test
    void externalCopyHasNoDownloadableRecipient() {
        TestPrincipals.authenticate("io", "IO");
        var copy = service.route(1L, CopyRecipientKind.EXTERNAL_PARTY, null, "Driver");

        TestPrincipals.authenticateAs(RECIPIENT, "recipient", "CLAIMANT");
        assertThrows(AuthorizationException.class,
                () -> service.authorizeCopyDownload(copy.id()));
    }

    @Test
    void pendingOrFailedCopiesCannotBeAcknowledgedToBypassDownloadRestrictions() {
        var pending = copies.save(com.tribunaltrack.forms.domain.model.FormCopy.internal(
                1L, caseAId, RECIPIENT, "Recipient"));
        TestPrincipals.authenticateAs(RECIPIENT, "recipient", "CLAIMANT");
        for (var copy : java.util.List.of(pending, pending.fail("Delivery failed"))) {
            copies.save(copy);
            assertThrows(ValidationException.class, () -> service.acknowledge(copy.id()));
            assertThrows(ValidationException.class, () -> service.authorizeCopyDownload(copy.id()));
        }
    }

    @Test
    void copyWithMismatchedCaseCannotBeDownloaded() {
        var copy = copies.save(com.tribunaltrack.forms.domain.model.FormCopy.internal(
                1L, caseBId, RECIPIENT, "Recipient").markDelivered(Instant.now()));
        TestPrincipals.authenticateAs(RECIPIENT, "recipient", "CLAIMANT");
        assertThrows(ValidationException.class, () -> service.authorizeCopyDownload(copy.id()));
    }

    @Test
    void submissionRoutingCreatesTheDocumentedInternalCopiesIdempotently() {
        var user = mock(com.tribunaltrack.identity.domain.model.User.class);
        when(user.canAuthenticate()).thenReturn(true);
        when(user.role()).thenReturn(com.tribunaltrack.identity.domain.model.Role.rehydrate(
                1L, com.tribunaltrack.identity.domain.vo.RoleName.of("CLAIMANT"), "Claimant", java.util.Set.of()));
        when(users.findById(RECIPIENT)).thenReturn(Optional.of(user));
        participants.save(com.tribunaltrack.caseregistry.domain.model.CaseParticipant.assign(
                caseAId, RECIPIENT, com.tribunaltrack.caseregistry.domain.vo.ParticipantRole.CLAIMANT,
                null, null, 1L, Instant.now()));

        service.routeForSubmission(3L);
        service.routeForSubmission(3L);

        var routed = copies.findByFormSubmissionId(3L);
        assertEquals(1, routed.size());
        assertEquals(CopyRecipientKind.INTERNAL_USER, routed.get(0).recipientKind());
        assertEquals(RECIPIENT, routed.get(0).recipientUserId());
        assertEquals("Victim(s)", routed.get(0).recipientLabel());
    }

    @Test
    void staleOrMissingParticipantAccountReceivesNoNewCopy() {
        participants.save(com.tribunaltrack.caseregistry.domain.model.CaseParticipant.assign(
                caseAId, RECIPIENT, com.tribunaltrack.caseregistry.domain.vo.ParticipantRole.CLAIMANT,
                null, null, 1L, Instant.now()));
        service.routeForSubmission(3L);
        assertEquals(CopyRecipientKind.EXTERNAL_PARTY,
                copies.findByFormSubmissionId(3L).get(0).recipientKind());
    }
}
