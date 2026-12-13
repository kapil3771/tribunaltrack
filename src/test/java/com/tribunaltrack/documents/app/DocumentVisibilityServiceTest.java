package com.tribunaltrack.documents.app;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseParticipantRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.model.InsurancePolicy;
import com.tribunaltrack.caseregistry.domain.repository.InsurancePolicyRepository;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.documents.domain.event.DocumentVisibilityChangedEvent;
import com.tribunaltrack.documents.domain.model.DocumentDescriptor;
import com.tribunaltrack.documents.domain.repository.DocumentDescriptorRepository;
import com.tribunaltrack.documents.domain.vo.DocumentCategory;
import com.tribunaltrack.documents.domain.vo.DocumentStatus;
import com.tribunaltrack.documents.domain.vo.DocumentVisibility;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

/** Patch E3 — only case staff may reclassify documents, and policy scope must match the case. */
class DocumentVisibilityServiceTest {

    private final InMemoryCaseRepository cases = new InMemoryCaseRepository();
    private final InMemoryCaseParticipantRepository participants =
            new InMemoryCaseParticipantRepository();
    private final DocumentDescriptorRepository documents = mock(DocumentDescriptorRepository.class);
    private final InsurancePolicyRepository policies = mock(InsurancePolicyRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);

    private CaseAccessService access;
    private DocumentVisibilityService service;
    private Case caseA;
    private Case caseB;
    private DocumentDescriptor document;

    @BeforeEach
    void setUp() {
        access = new CaseAccessService(cases, participants);
        service = new DocumentVisibilityService(documents, policies, access, events);

        TestPrincipals.authenticate("alice", "IO");
        caseA = cases.save(Case.register(
                FirIdentifier.of("A/2024", LocalDate.now(), "PS-A", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));
        TestPrincipals.authenticate("bob", "IO");
        caseB = cases.save(Case.register(
                FirIdentifier.of("B/2024", LocalDate.now(), "PS-B", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));

        document = new DocumentDescriptor(1L, caseA.id(), DocumentCategory.MEDICAL_RECORD, "MRI",
                2L, DocumentStatus.AVAILABLE, 1, Instant.now(),
                DocumentVisibility.OWNER_OVERSIGHT_ONLY, null);
        when(documents.findById(1L)).thenReturn(Optional.of(document));
        when(documents.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    @Test
    void ownerCanReclassifyAndAuditEventIsPublished() {
        TestPrincipals.authenticate("alice", "IO");
        DocumentDescriptor updated = service.changeVisibility(
                1L, DocumentVisibility.ASSIGNED_CASE_PARTICIPANTS, null, 1L);

        assertEquals(DocumentVisibility.ASSIGNED_CASE_PARTICIPANTS, updated.visibility());
        assertNull(updated.insurancePolicyId());
        verify(events).publishEvent(any(DocumentVisibilityChangedEvent.class));
    }

    @Test
    void policyScopedVisibilityRequiresPolicyOnSameCase() {
        when(policies.findById(5L)).thenReturn(Optional.of(InsurancePolicy.rehydrate(
                5L, caseA.id(), null, "POL-1", null, "Insurer", null)));
        when(policies.findById(6L)).thenReturn(Optional.of(InsurancePolicy.rehydrate(
                6L, caseB.id(), null, "POL-2", null, "Insurer", null)));

        TestPrincipals.authenticate("alice", "IO");
        DocumentDescriptor scoped = service.changeVisibility(
                1L, DocumentVisibility.ASSIGNED_INSURER_POLICY, 5L, 1L);
        assertEquals(5L, scoped.insurancePolicyId());

        assertThrows(ValidationException.class, () -> service.changeVisibility(
                1L, DocumentVisibility.ASSIGNED_INSURER_POLICY, 6L, 1L));
        assertThrows(ValidationException.class, () -> service.changeVisibility(
                1L, DocumentVisibility.ASSIGNED_INSURER_POLICY, null, 1L));
        assertThrows(ValidationException.class, () -> service.changeVisibility(
                1L, DocumentVisibility.OWNER_OVERSIGHT_ONLY, 5L, 1L));
    }

    @Test
    void nonOwnerIoCannotReclassifyForeignDocument() {
        TestPrincipals.authenticate("bob", "IO");
        assertThrows(AuthorizationException.class, () -> service.changeVisibility(
                1L, DocumentVisibility.ASSIGNED_CASE_PARTICIPANTS, null, 1L));
        verify(documents, never()).save(any());
    }

    @Test
    void participantCannotBroadenVisibility() {
        participants.save(CaseParticipant.assign(
                caseA.id(), 10L, ParticipantRole.INSURER, 5L, 2L, Instant.now()));

        TestPrincipals.authenticateAs(10L, "ins", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> service.changeVisibility(
                1L, DocumentVisibility.ASSIGNED_CASE_PARTICIPANTS, null, 10L));
    }
}
