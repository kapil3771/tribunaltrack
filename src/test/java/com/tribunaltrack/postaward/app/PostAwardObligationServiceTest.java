package com.tribunaltrack.postaward.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.compensation.domain.model.Award;
import com.tribunaltrack.compensation.domain.repository.AwardRepository;
import com.tribunaltrack.compensation.domain.vo.AwardBasis;
import com.tribunaltrack.compensation.domain.vo.AwardStatus;
import com.tribunaltrack.postaward.domain.event.PostAwardObligationRecordedEvent;
import com.tribunaltrack.postaward.domain.event.PostAwardObligationStatusChangedEvent;
import com.tribunaltrack.postaward.domain.model.PostAwardObligation;
import com.tribunaltrack.postaward.domain.repository.PostAwardObligationRepository;
import com.tribunaltrack.postaward.domain.vo.ObligationCategory;
import com.tribunaltrack.postaward.domain.vo.ObligationParty;
import com.tribunaltrack.postaward.domain.vo.ObligationStatus;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class PostAwardObligationServiceTest {

    private static final long CASE = 1L;
    private static final long ACTOR = 5L;

    private final PostAwardObligationRepository obligations = mock(PostAwardObligationRepository.class);
    private final AwardRepository awards = mock(AwardRepository.class);
    private final CaseAccessService caseAccess = mock(CaseAccessService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final PostAwardObligationService service =
            new PostAwardObligationService(obligations, awards, caseAccess, events);

    @BeforeEach
    void stubSave() {
        when(obligations.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void createDerivesResponsiblePartyAndStaysOpen() {
        PostAwardObligation created = service.create(
                CASE, null, ObligationCategory.IO_COPY_TO_CRIMINAL_COURT,
                "Criminal Court", null, null, ACTOR);

        assertEquals(ObligationStatus.OPEN, created.status());
        assertEquals(ObligationParty.INVESTIGATING_OFFICER, created.responsibleParty());
        assertFalse(created.tribunalControlled());
        assertNull(created.completedAt());
        assertNull(created.evidenceReference());
        verify(events).publishEvent(any(PostAwardObligationRecordedEvent.class));
    }

    @Test
    void createRejectsDueDateWithoutSource() {
        assertThrows(ValidationException.class, () -> service.create(
                CASE, null, ObligationCategory.DEPOSIT_NOTICE_AND_COMPLIANCE,
                "Claimant counsel", LocalDate.of(2026, 3, 1), null, ACTOR));
        verify(obligations, never()).save(any());
    }

    @Test
    void createAcceptsDueDateWithTribunalOrderSource() {
        PostAwardObligation created = service.create(
                CASE, null, ObligationCategory.DEPOSIT_NOTICE_AND_COMPLIANCE,
                "Claimant counsel", LocalDate.of(2026, 3, 1),
                "Tribunal order dated 2026-02-01", ACTOR);
        assertEquals(LocalDate.of(2026, 3, 1), created.dueDate());
    }

    @Test
    void createRejectsAwardFromAnotherCase() {
        when(awards.findById(9L)).thenReturn(Optional.of(award(9L, 2L)));
        assertThrows(ResourceNotFoundException.class, () -> service.create(
                CASE, 9L, ObligationCategory.MODE_OF_RELEASE, "Claimant", null, null, ACTOR));
        verify(obligations, never()).save(any());
    }

    @Test
    void createHidesUnknownAward() {
        when(awards.findById(9L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.create(
                CASE, 9L, ObligationCategory.MODE_OF_RELEASE, "Claimant", null, null, ACTOR));
    }

    @Test
    void createDeniedWithoutCaseWriteAccess() {
        when(caseAccess.requireCase(CASE)).thenThrow(new AuthorizationException("denied"));
        assertThrows(AuthorizationException.class, () -> service.create(
                CASE, null, ObligationCategory.MODE_OF_RELEASE, "Claimant", null, null, ACTOR));
        verify(obligations, never()).save(any());
    }

    @Test
    void externalDutyCannotBeCompletedWithoutEvidence() {
        PostAwardObligation obligation = openExternal();
        assertThrows(ValidationException.class, () -> obligation.markCompleted(
                LocalDate.of(2026, 3, 5), "   ", "Reported as filed", ACTOR));
        assertEquals(ObligationStatus.OPEN, obligation.status());
    }

    @Test
    void completionRequiresOutcome() {
        PostAwardObligation obligation = openExternal();
        assertThrows(ValidationException.class, () -> obligation.markCompleted(
                LocalDate.of(2026, 3, 5), "EVID-1", "  ", ACTOR));
    }

    @Test
    void terminalTransitionIsRejected() {
        PostAwardObligation obligation = openExternal();
        obligation.markCompleted(LocalDate.of(2026, 3, 5), "EVID-1", "Filed", ACTOR);
        assertThrows(ValidationException.class, () -> obligation.markSubmitted(
                LocalDate.of(2026, 3, 6), "EVID-2", ACTOR));
    }

    @Test
    void transitionPersistsAndPublishesEvent() {
        PostAwardObligation existing = externalObligation();
        when(obligations.findById(7L)).thenReturn(Optional.of(existing));

        PostAwardObligation result =
                service.markSubmitted(7L, LocalDate.of(2026, 3, 5), "EVID-1", ACTOR);

        assertEquals(ObligationStatus.SUBMITTED, result.status());
        assertEquals("EVID-1", result.evidenceReference());
        verify(events).publishEvent(any(PostAwardObligationStatusChangedEvent.class));
    }

    @Test
    void transitionDeniedAcrossCase() {
        when(obligations.findById(7L)).thenReturn(Optional.of(externalObligation()));
        when(caseAccess.requireCase(CASE)).thenThrow(new AuthorizationException("denied"));

        assertThrows(AuthorizationException.class,
                () -> service.markCompleted(7L, LocalDate.of(2026, 3, 5), "EVID-1", "Filed", ACTOR));
        verify(obligations, never()).save(any());
    }

    @Test
    void readIsHiddenWhenCaseReadAccessDenied() {
        when(obligations.findById(7L)).thenReturn(Optional.of(externalObligation()));
        when(caseAccess.requireCaseRead(CASE)).thenThrow(new AuthorizationException("denied"));
        assertThrows(AuthorizationException.class, () -> service.get(7L));
    }

    @Test
    void unknownObligationIsNotFound() {
        when(obligations.findById(7L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.get(7L));
    }

    private PostAwardObligation openExternal() {
        return PostAwardObligation.open(CASE, null, ObligationCategory.IO_COPY_TO_CRIMINAL_COURT,
                "Criminal Court", null, null, ACTOR);
    }

    private PostAwardObligation externalObligation() {
        return PostAwardObligation.rehydrate(7L, CASE, null,
                ObligationCategory.IO_COPY_TO_CRIMINAL_COURT, "Criminal Court", null, null,
                ObligationStatus.OPEN, null, null, null, null, null, ACTOR, ACTOR, Instant.now());
    }

    private Award award(long id, long caseId) {
        return Award.rehydrate(id, caseId, 1L, AwardBasis.CONSENT, Money.inr(100),
                AwardStatus.DRAFT, null, Money.zero(), null, null, null);
    }
}
