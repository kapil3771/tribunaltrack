package com.tribunaltrack.compensation.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.compensation.domain.event.MacadInstrumentRecordedEvent;
import com.tribunaltrack.compensation.domain.model.Award;
import com.tribunaltrack.compensation.domain.model.MacadInstrument;
import com.tribunaltrack.compensation.domain.model.MacadInstrumentTerm;
import com.tribunaltrack.compensation.domain.repository.AwardRepository;
import com.tribunaltrack.compensation.domain.repository.MacadInstrumentRepository;
import com.tribunaltrack.compensation.domain.vo.AwardBasis;
import com.tribunaltrack.compensation.domain.vo.AwardStatus;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class MacadInstrumentServiceTest {

    private static final long CASE = 1L;
    private static final long AWARD = 5L;

    private final MacadInstrumentRepository instruments = mock(MacadInstrumentRepository.class);
    private final AwardRepository awards = mock(AwardRepository.class);
    private final CaseAccessService caseAccess = mock(CaseAccessService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final MacadInstrumentService service =
            new MacadInstrumentService(instruments, awards, caseAccess, events);

    @BeforeEach
    void stub() {
        when(instruments.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(awards.findById(AWARD)).thenReturn(Optional.of(award(AwardStatus.DISBURSED)));
    }

    @Test
    void recordsInstrumentAndOrderedScheduleAndPublishesEvent() {
        MacadInstrument saved = service.record(
                AWARD, "Order dated 2026-06-01", "Fixed deposit",
                Money.inr(50000), LocalDate.of(2026, 6, 2), schedule());

        assertEquals(CASE, saved.caseId());
        assertEquals(AWARD, saved.awardId());
        assertEquals("Order dated 2026-06-01", saved.orderReference());
        assertEquals(3, saved.terms().size());
        assertEquals(1, saved.terms().get(0).sequenceNo());
        assertEquals(3, saved.terms().get(2).sequenceNo());
        verify(events).publishEvent(any(MacadInstrumentRecordedEvent.class));
    }

    @Test
    void rejectsOutOfOrderSchedule() {
        List<MacadInstrumentTerm> unordered = List.of(term(2), term(1));
        assertThrows(ValidationException.class, () -> service.record(
                AWARD, "order", "Fixed deposit", Money.inr(100), null, unordered));
        verify(instruments, never()).save(any());
    }

    @Test
    void rejectsDuplicateScheduleSequence() {
        List<MacadInstrumentTerm> duplicate = List.of(term(1), term(1));
        assertThrows(ValidationException.class, () -> service.record(
                AWARD, "order", "Fixed deposit", Money.inr(100), null, duplicate));
    }

    @Test
    void rejectsEmptySchedule() {
        assertThrows(ValidationException.class, () -> service.record(
                AWARD, "order", "Fixed deposit", Money.inr(100), null, List.of()));
    }

    @Test
    void rejectsNegativePrincipal() {
        assertThrows(ValidationException.class, () -> service.record(
                AWARD, "order", "Fixed deposit", Money.inr(-1), null, schedule()));
    }

    @Test
    void rejectsBlankOrderReference() {
        assertThrows(ValidationException.class, () -> service.record(
                AWARD, "  ", "Fixed deposit", Money.inr(100), null, schedule()));
    }

    @Test
    void rejectsClosedAward() {
        when(awards.findById(AWARD)).thenReturn(Optional.of(award(AwardStatus.CLOSED)));
        assertThrows(ValidationException.class, () -> service.record(
                AWARD, "order", "Fixed deposit", Money.inr(100), null, schedule()));
        verify(instruments, never()).save(any());
    }

    @Test
    void rejectsUnknownAward() {
        when(awards.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.record(
                99L, "order", "Fixed deposit", Money.inr(100), null, schedule()));
    }

    @Test
    void deniesOutOfScopeCase() {
        when(caseAccess.requireCase(CASE)).thenThrow(new AuthorizationException("denied"));
        assertThrows(AuthorizationException.class, () -> service.record(
                AWARD, "order", "Fixed deposit", Money.inr(100), null, schedule()));
        verify(instruments, never()).save(any());
    }

    private Award award(AwardStatus status) {
        return Award.rehydrate(
                AWARD, CASE, 2L, AwardBasis.CONSENT, Money.inr(50000), status,
                LocalDate.of(2026, 6, 1), Money.zero(), null, 1L, null);
    }

    private List<MacadInstrumentTerm> schedule() {
        return List.of(term(1), term(2), term(3));
    }

    private MacadInstrumentTerm term(int sequence) {
        return new MacadInstrumentTerm(
                null, null, sequence, LocalDate.of(2026, 7, 1).plusMonths(sequence),
                Money.inr(10000), "Instalment " + sequence);
    }
}
