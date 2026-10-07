package com.tribunaltrack.procedural.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.procedural.domain.event.HearingScheduledEvent;
import com.tribunaltrack.procedural.domain.event.HearingStatusChangedEvent;
import com.tribunaltrack.procedural.domain.model.Hearing;
import com.tribunaltrack.procedural.domain.repository.HearingRepository;
import com.tribunaltrack.procedural.domain.vo.HearingPurpose;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Hearing scheduling and adjudication (PROC-002). */
@Service
public class HearingService {

    private final HearingRepository hearings;
    private final CaseAccessService caseAccess;
    private final ApplicationEventPublisher events;

    public HearingService(
            HearingRepository hearings, CaseAccessService caseAccess, ApplicationEventPublisher events) {
        this.hearings = hearings;
        this.caseAccess = caseAccess;
        this.events = events;
    }

    @Transactional
    public Hearing schedule(
            Long caseId, HearingPurpose purpose, LocalDate scheduledDate, String scheduledTime,
            String location, Long actor) {
        caseAccess.requireCase(caseId);
        Hearing saved = hearings.save(
                Hearing.schedule(caseId, purpose, scheduledDate, scheduledTime, location, actor));
        events.publishEvent(new HearingScheduledEvent(saved.id(), saved.caseId(), saved.purpose().name()));
        return saved;
    }

    @Transactional(readOnly = true)
    public Hearing get(Long hearingId) {
        Hearing hearing = require(hearingId);
        caseAccess.requireCaseRead(hearing.caseId());
        return hearing;
    }

    @Transactional(readOnly = true)
    public List<Hearing> listByCase(Long caseId) {
        caseAccess.requireCaseRead(caseId);
        return hearings.findByCaseId(caseId);
    }

    @Transactional
    public Hearing reschedule(
            Long hearingId, LocalDate scheduledDate, String scheduledTime, String location, Long actor) {
        return transition(hearingId, "RESCHEDULED",
                hearing -> hearing.reschedule(scheduledDate, scheduledTime, location, actor));
    }

    @Transactional
    public Hearing recordHeld(Long hearingId, LocalDate heldOn, String outcomeNotes, Long actor) {
        return transition(hearingId, "HELD", hearing -> hearing.recordHeld(heldOn, outcomeNotes, actor));
    }

    @Transactional
    public Hearing adjourn(Long hearingId, String reason, LocalDate nextHearingDate, Long actor) {
        return transition(hearingId, "ADJOURNED",
                hearing -> hearing.adjourn(reason, nextHearingDate, actor));
    }

    @Transactional
    public Hearing cancel(Long hearingId, String reason, Long actor) {
        return transition(hearingId, "CANCELLED", hearing -> hearing.cancel(reason, actor));
    }

    private Hearing transition(Long hearingId, String transition, Consumer<Hearing> change) {
        Hearing hearing = require(hearingId);
        caseAccess.requireCase(hearing.caseId());
        change.accept(hearing);
        Hearing saved = hearings.save(hearing);
        events.publishEvent(new HearingStatusChangedEvent(
                saved.id(), saved.caseId(), transition, saved.status().name()));
        return saved;
    }

    private Hearing require(Long hearingId) {
        return hearings.findById(hearingId)
                .orElseThrow(() -> ResourceNotFoundException.of("Hearing", hearingId));
    }
}
