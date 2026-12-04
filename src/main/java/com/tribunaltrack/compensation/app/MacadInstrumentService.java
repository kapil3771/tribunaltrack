package com.tribunaltrack.compensation.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.compensation.domain.event.MacadInstrumentRecordedEvent;
import com.tribunaltrack.compensation.domain.model.Award;
import com.tribunaltrack.compensation.domain.model.MacadInstrument;
import com.tribunaltrack.compensation.domain.model.MacadInstrumentTerm;
import com.tribunaltrack.compensation.domain.repository.AwardRepository;
import com.tribunaltrack.compensation.domain.repository.MacadInstrumentRepository;
import com.tribunaltrack.compensation.domain.vo.AwardStatus;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.time.LocalDate;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records the MACAD/Form XIX instrument foundation: a protected-fund instrument
 * directed by the Tribunal, with its ordered schedule of instalments/terms
 * (Decision C, first phase).
 *
 * <p>Scope: instrument and schedule only. Actual payments, bank evidence,
 * reconciliation, maturity/final settlement, premature closure/partial release
 * and nominee/death handling are later phases and are not modelled here.
 *
 * <p>Record scope uses {@link CaseAccessService#requireCase(Long)} for mutation
 * and {@link CaseAccessService#requireCaseRead(Long)} for reads; the RBAC
 * permission gate lives on the controller. The award's case is authoritative, so
 * a client cannot attach an instrument to a foreign case.
 */
@Service
public class MacadInstrumentService {

    private final MacadInstrumentRepository instruments;
    private final AwardRepository awards;
    private final CaseAccessService caseAccess;
    private final ApplicationEventPublisher events;

    public MacadInstrumentService(
            MacadInstrumentRepository instruments,
            AwardRepository awards,
            CaseAccessService caseAccess,
            ApplicationEventPublisher events) {
        this.instruments = instruments;
        this.awards = awards;
        this.caseAccess = caseAccess;
        this.events = events;
    }

    @Transactional
    public MacadInstrument record(
            Long awardId,
            String orderReference,
            String instrument,
            Money principalAmount,
            LocalDate openedOn,
            List<MacadInstrumentTerm> terms) {
        Award award = awards.findById(awardId)
                .orElseThrow(() -> ResourceNotFoundException.of("Award", awardId));
        caseAccess.requireCase(award.caseId());
        if (award.status() == AwardStatus.CLOSED) {
            throw new ValidationException(
                    "A MACAD instrument cannot be recorded for a closed award");
        }
        MacadInstrument saved = instruments.save(MacadInstrument.create(
                award.caseId(), awardId, orderReference, instrument, principalAmount, openedOn, terms));
        events.publishEvent(new MacadInstrumentRecordedEvent(
                saved.id(), saved.caseId(), saved.awardId(), saved.orderReference(), saved.terms().size()));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<MacadInstrument> listByAward(Long awardId) {
        Award award = awards.findById(awardId)
                .orElseThrow(() -> ResourceNotFoundException.of("Award", awardId));
        caseAccess.requireCaseRead(award.caseId());
        return instruments.findByAwardId(awardId);
    }

    @Transactional(readOnly = true)
    public MacadInstrument get(Long instrumentId) {
        MacadInstrument instrument = instruments.findById(instrumentId)
                .orElseThrow(() -> ResourceNotFoundException.of("MacadInstrument", instrumentId));
        caseAccess.requireCaseRead(instrument.caseId());
        return instrument;
    }
}
