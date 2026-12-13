package com.tribunaltrack.documents.app;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseParticipantRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.documents.app.port.ContentInspector;
import com.tribunaltrack.documents.app.port.MalwareScanner;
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
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

/** Document endpoints addressed by global document id must honour case scope (TT-CRIT-002). */
class DocumentsCaseScopeTest {

    private final InMemoryCaseRepository cases = new InMemoryCaseRepository();
    private final InMemoryCaseParticipantRepository participants =
            new InMemoryCaseParticipantRepository();
    private DocumentDescriptorRepository documents;
    private DocumentVersionRepository versions;
    private Case caseB;
    private DocumentDescriptor docOfB;
    private CaseAccessService access;
    private DocumentAccessService documentAccess;

    @BeforeEach
    void setUp() {
        access = new CaseAccessService(cases, participants);
        documentAccess = new DocumentAccessService(access);
        documents = mock(DocumentDescriptorRepository.class);
        versions = mock(DocumentVersionRepository.class);

        TestPrincipals.authenticate("alice", "IO");
        cases.save(Case.register(
                FirIdentifier.of("A/2024", LocalDate.now(), "PS-A", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));

        TestPrincipals.authenticate("bob", "IO");
        caseB = cases.save(Case.register(
                FirIdentifier.of("B/2024", LocalDate.now(), "PS-B", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));

        docOfB = new DocumentDescriptor(
                7L, caseB.id(), DocumentCategory.FIR_COPY, "FIR", 2L,
                DocumentStatus.AVAILABLE, 1, Instant.now(),
                DocumentVisibility.OWNER_OVERSIGHT_ONLY, null);
        when(documents.findById(7L)).thenReturn(Optional.of(docOfB));
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    private DocumentRetrievalService retrieval() {
        return new DocumentRetrievalService(documents, versions, mock(ObjectStorage.class),
                new IntegrityService(), access, documentAccess);
    }

    @Test
    void retrieveByIdDeniesForeignCase() {
        DocumentRetrievalService retrieval = retrieval();

        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class, () -> retrieval.get(7L));

        TestPrincipals.authenticate("bob", "IO");
        assertEquals(docOfB, retrieval.get(7L));
    }

    @Test
    void unclassifiedDocumentRemainsRestrictedToParticipants() {
        // Default visibility is OWNER_OVERSIGHT_ONLY, so an active participant link
        // must not open unclassified evidence/private material.
        participants.save(CaseParticipant.assign(
                caseB.id(), 1L, ParticipantRole.INSURER, 5L, 2L, Instant.now()));
        DocumentRetrievalService retrieval = retrieval();

        TestPrincipals.authenticateAs(1L, "ins", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> retrieval.get(7L));
        assertTrue(retrieval.list(caseB.id()).isEmpty());
    }

    @Test
    void archiveByIdDeniesForeignCase() {
        DocumentVersionService lifecycle = new DocumentVersionService(documents, access);
        when(documents.save(any())).thenAnswer(inv -> inv.getArgument(0));

        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class, () -> lifecycle.archive(7L));

        TestPrincipals.authenticate("bob", "IO");
        assertEquals(DocumentStatus.ARCHIVED, lifecycle.archive(7L).status());
    }

    @Test
    void uploadVersionDeniesForeignCaseBeforeStorage() {
        ObjectStorage storage = mock(ObjectStorage.class);
        DocumentUploadService uploads = new DocumentUploadService(
                access, documents, versions, storage, mock(MalwareScanner.class),
                mock(ContentInspector.class), new IntegrityService(),
                mock(ApplicationEventPublisher.class));

        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class, () -> uploads.uploadVersion(
                7L, "fir.pdf", "application/pdf", new byte[] {1}, 2L));
        verifyNoInteractions(storage);
    }
}
