package com.tribunaltrack.forms.app;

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
import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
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
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import tools.jackson.databind.ObjectMapper;

/**
 * Record-scoped access tests for Forms (TT-CRIT-002). A global submission id
 * must be authorized against the submission's actual owning case, and
 * caller-supplied case ids must not grant access to another case's records.
 */
class FormsCaseScopeTest {

    private final InMemoryCaseRepository cases = new InMemoryCaseRepository();
    private FormSubmissionRepository submissions;
    private FormValidationService validation;
    private FormProjectionService projection;
    private ObjectMapper objectMapper;
    private ApplicationEventPublisher events;
    private Case caseA;
    private Case caseB;
    private FormSubmission submissionOfB;
    private FormSubmissionService service;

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

        submissions = mock(FormSubmissionRepository.class);
        validation = mock(FormValidationService.class);
        projection = mock(FormProjectionService.class);
        objectMapper = mock(ObjectMapper.class);
        events = mock(ApplicationEventPublisher.class);

        submissionOfB = FormSubmission.rehydrate(
                7L, caseB.id(), FormNumber.I, "{\"a\":1}", 2L, Instant.now(),
                FormStatus.SUBMITTED, Instant.now(), 2L);
        when(submissions.findById(7L)).thenReturn(Optional.of(submissionOfB));
        when(submissions.findByCaseId(caseB.id())).thenReturn(List.of(submissionOfB));
        when(submissions.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service = new FormSubmissionService(
                new CaseAccessService(cases), submissions, validation, projection,
                objectMapper, events, (caseId, number) -> { }, new FormSubmitterPolicy());
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    @Test
    void ownerReadsOwnSubmissionByGlobalId() {
        TestPrincipals.authenticate("bob", "IO");
        assertEquals(submissionOfB, service.get(7L));
    }

    @Test
    void crossCaseGlobalIdReadIsDenied() {
        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class, () -> service.get(7L));
    }

    @Test
    void crossCaseListIsDenied() {
        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class, () -> service.list(caseB.id()));
    }

    @Test
    void oversightRoleReadsForeignSubmission() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertEquals(submissionOfB, service.get(7L));
        assertEquals(1, service.list(caseB.id()).size());
    }

    @Test
    void unknownSubmissionRemainsNotFound() {
        TestPrincipals.authenticate("bob", "IO");
        assertThrows(ResourceNotFoundException.class, () -> service.get(99L));
    }

    @Test
    void crossCaseSubmitIsDeniedAndPersistsNothing() {
        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class,
                () -> service.submit(caseB.id(), FormNumber.I, Map.of("k", "v"), 2L));

        verify(submissions, never()).save(any());
        verify(submissions, never()).existsByCaseIdAndFormNumber(any(), any());
        verify(events, never()).publishEvent(any(FormSubmittedEvent.class));
    }

    @Test
    void ownerCanSubmitToOwnCase() {
        TestPrincipals.authenticate("alice", "IO");
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"k\":\"v\"}");
        when(submissions.existsByCaseIdAndFormNumber(caseA.id(), FormNumber.I)).thenReturn(false);

        FormSubmission saved = service.submit(caseA.id(), FormNumber.I, Map.of("k", "v"), 2L);

        assertNotNull(saved);
        verify(submissions).save(any());
        verify(events).publishEvent(any(FormSubmittedEvent.class));
    }
}
