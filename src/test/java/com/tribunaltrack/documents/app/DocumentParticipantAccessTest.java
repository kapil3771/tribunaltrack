package com.tribunaltrack.documents.app;

import static org.junit.jupiter.api.Assertions.*;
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
import com.tribunaltrack.documents.app.port.ObjectStorage;
import com.tribunaltrack.documents.domain.model.DocumentDescriptor;
import com.tribunaltrack.documents.domain.repository.DocumentDescriptorRepository;
import com.tribunaltrack.documents.domain.repository.DocumentVersionRepository;
import com.tribunaltrack.documents.domain.vo.DocumentCategory;
import com.tribunaltrack.documents.domain.vo.DocumentStatus;
import com.tribunaltrack.documents.domain.vo.DocumentVisibility;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Patch E3 — participant-scoped document visibility. Verifies that document
 * reads (metadata, versions, download) honour the stored visibility scope and
 * never leak out-of-scope documents through lists.
 */
class DocumentParticipantAccessTest {

    private static final long INSURER_POLICY = 5L;
    private static final long OTHER_POLICY = 6L;

    private final InMemoryCaseRepository cases = new InMemoryCaseRepository();
    private final InMemoryCaseParticipantRepository participants =
            new InMemoryCaseParticipantRepository();
    private final DocumentDescriptorRepository documents = mock(DocumentDescriptorRepository.class);
    private final DocumentVersionRepository versions = mock(DocumentVersionRepository.class);
    private final ObjectStorage storage = mock(ObjectStorage.class);

    private CaseAccessService access;
    private DocumentAccessService documentAccess;
    private DocumentRetrievalService retrieval;
    private Case caseA;
    private Case caseB;

    @BeforeEach
    void setUp() {
        access = new CaseAccessService(cases, participants);
        documentAccess = new DocumentAccessService(access);
        retrieval = new DocumentRetrievalService(
                documents, versions, storage, new IntegrityService(), access, documentAccess);

        TestPrincipals.authenticate("alice", "IO");
        caseA = cases.save(Case.register(
                FirIdentifier.of("A/2024", LocalDate.now(), "PS-A", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));
        TestPrincipals.authenticate("bob", "IO");
        caseB = cases.save(Case.register(
                FirIdentifier.of("B/2024", LocalDate.now(), "PS-B", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    private DocumentDescriptor doc(long id, Long caseId, DocumentVisibility visibility, Long policyId) {
        return new DocumentDescriptor(id, caseId, DocumentCategory.FIR_COPY, "Doc " + id, 2L,
                DocumentStatus.AVAILABLE, 1, Instant.now(), visibility, policyId);
    }

    private void register(DocumentDescriptor... docs) {
        for (DocumentDescriptor doc : docs) {
            when(documents.findById(doc.id())).thenReturn(Optional.of(doc));
        }
        when(documents.findByCaseId(caseA.id())).thenReturn(List.of(docs));
    }

    private void assign(long caseId, long userId, ParticipantRole role, Long policyId) {
        participants.save(CaseParticipant.assign(caseId, userId, role, policyId, 99L, Instant.now()));
    }

    private void assignRevoked(long caseId, long userId, ParticipantRole role, Long policyId) {
        CaseParticipant participant = participants.save(
                CaseParticipant.assign(caseId, userId, role, policyId, 99L, Instant.now()));
        participant.revoke(Instant.now());
        participants.save(participant);
    }

    @Test
    void legacyOwnerOversightDocumentDeniedToParticipantsButVisibleToOwner() {
        DocumentDescriptor restricted = doc(1L, caseA.id(), DocumentVisibility.OWNER_OVERSIGHT_ONLY, null);
        register(restricted);
        assign(caseA.id(), 10L, ParticipantRole.INSURER, INSURER_POLICY);

        TestPrincipals.authenticateAs(10L, "ins", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> retrieval.get(1L));
        assertThrows(AuthorizationException.class, () -> retrieval.download(1L, 1));
        assertTrue(retrieval.list(caseA.id()).isEmpty());

        TestPrincipals.authenticate("alice", "IO");
        assertEquals(restricted, retrieval.get(1L));

        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertEquals(restricted, retrieval.get(1L));
    }

    @Test
    void caseParticipantVisibleDocumentReadableByAssignedInsurerAndSlsa() {
        DocumentDescriptor shared = doc(2L, caseA.id(), DocumentVisibility.ASSIGNED_CASE_PARTICIPANTS, null);
        register(shared);
        assign(caseA.id(), 10L, ParticipantRole.INSURER, INSURER_POLICY);
        assign(caseA.id(), 11L, ParticipantRole.SLSA, null);

        TestPrincipals.authenticateAs(10L, "ins", "INSURANCE_OFFICER");
        assertEquals(shared, retrieval.get(2L));
        assertEquals(List.of(shared), retrieval.list(caseA.id()));

        TestPrincipals.authenticateAs(11L, "slsa", "SLSA_REP");
        assertEquals(shared, retrieval.get(2L));
    }

    @Test
    void policyScopedDocumentOnlyReadableByInsurerAssignedToThatExactPolicy() {
        DocumentDescriptor scoped = doc(3L, caseA.id(), DocumentVisibility.ASSIGNED_INSURER_POLICY, INSURER_POLICY);
        register(scoped);
        assign(caseA.id(), 10L, ParticipantRole.INSURER, INSURER_POLICY);
        assign(caseA.id(), 12L, ParticipantRole.INSURER, OTHER_POLICY);
        assign(caseA.id(), 11L, ParticipantRole.SLSA, null);

        TestPrincipals.authenticateAs(10L, "ins", "INSURANCE_OFFICER");
        assertEquals(scoped, retrieval.get(3L));

        TestPrincipals.authenticateAs(12L, "ins2", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> retrieval.get(3L));
        assertThrows(AuthorizationException.class, () -> retrieval.download(3L, 1));
        assertTrue(retrieval.list(caseA.id()).isEmpty());

        TestPrincipals.authenticateAs(11L, "slsa", "SLSA_REP");
        assertThrows(AuthorizationException.class, () -> retrieval.get(3L));
    }

    @Test
    void changedPolicyAssignmentRemovesPreviouslyReadableDocumentFromTheList() {
        DocumentDescriptor scoped = doc(13L, caseA.id(),
                DocumentVisibility.ASSIGNED_INSURER_POLICY, INSURER_POLICY);
        register(scoped);
        CaseParticipant link = participants.save(CaseParticipant.assign(
                caseA.id(), 10L, ParticipantRole.INSURER, INSURER_POLICY, 99L, Instant.now()));
        TestPrincipals.authenticateAs(10L, "ins", "INSURANCE_OFFICER");
        assertEquals(List.of(scoped), retrieval.list(caseA.id()));

        link.revoke(Instant.now());
        participants.save(link);
        assign(caseA.id(), 10L, ParticipantRole.INSURER, OTHER_POLICY);

        assertTrue(retrieval.list(caseA.id()).isEmpty());
        assertThrows(AuthorizationException.class, () -> retrieval.get(scoped.id()));
    }

    @Test
    void unassignedRevokedAndRoleMismatchedParticipantsAreDenied() {
        DocumentDescriptor shared = doc(4L, caseA.id(), DocumentVisibility.ASSIGNED_CASE_PARTICIPANTS, null);
        register(shared);
        assignRevoked(caseA.id(), 10L, ParticipantRole.INSURER, INSURER_POLICY);
        assign(caseA.id(), 11L, ParticipantRole.SLSA, null);

        TestPrincipals.authenticateAs(99L, "stranger", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> retrieval.get(4L));

        TestPrincipals.authenticateAs(10L, "revoked", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> retrieval.get(4L));

        // Assignment role no longer matches the authenticated role (role-change guard).
        TestPrincipals.authenticateAs(11L, "slsa", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> retrieval.get(4L));
    }

    @Test
    void crossCaseParticipantCannotReadDocument() {
        DocumentDescriptor shared = doc(5L, caseA.id(), DocumentVisibility.ASSIGNED_CASE_PARTICIPANTS, null);
        register(shared);
        assign(caseB.id(), 10L, ParticipantRole.INSURER, INSURER_POLICY);

        TestPrincipals.authenticateAs(10L, "ins", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> retrieval.get(5L));
        assertThrows(AuthorizationException.class, () -> retrieval.list(caseA.id()));
    }

    @Test
    void listFiltersOutInaccessibleDocumentsWithoutLeakingThem() {
        DocumentDescriptor restricted = doc(6L, caseA.id(), DocumentVisibility.OWNER_OVERSIGHT_ONLY, null);
        DocumentDescriptor shared = doc(7L, caseA.id(), DocumentVisibility.ASSIGNED_CASE_PARTICIPANTS, null);
        DocumentDescriptor ownPolicy = doc(8L, caseA.id(), DocumentVisibility.ASSIGNED_INSURER_POLICY, INSURER_POLICY);
        DocumentDescriptor otherPolicy = doc(9L, caseA.id(), DocumentVisibility.ASSIGNED_INSURER_POLICY, OTHER_POLICY);
        register(restricted, shared, ownPolicy, otherPolicy);
        assign(caseA.id(), 10L, ParticipantRole.INSURER, INSURER_POLICY);

        TestPrincipals.authenticateAs(10L, "ins", "INSURANCE_OFFICER");
        assertEquals(List.of(shared, ownPolicy), retrieval.list(caseA.id()));

        // Owner/oversight still see the whole set.
        TestPrincipals.authenticate("alice", "IO");
        assertEquals(4, retrieval.list(caseA.id()).size());
    }

    @Test
    void versionsEndpointUsesSameDocumentAuthorization() {
        DocumentDescriptor restricted = doc(10L, caseA.id(), DocumentVisibility.OWNER_OVERSIGHT_ONLY, null);
        register(restricted);
        assign(caseA.id(), 10L, ParticipantRole.INSURER, INSURER_POLICY);

        TestPrincipals.authenticateAs(10L, "ins", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> retrieval.versions(10L));
    }
}
