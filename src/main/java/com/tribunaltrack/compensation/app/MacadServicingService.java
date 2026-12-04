package com.tribunaltrack.compensation.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.compensation.domain.event.MacadMaturedSettledEvent;
import com.tribunaltrack.compensation.domain.event.MacadPaymentRecordedEvent;
import com.tribunaltrack.compensation.domain.model.MacadInstrument;
import com.tribunaltrack.compensation.domain.model.MacadInstrumentTerm;
import com.tribunaltrack.compensation.domain.model.MacadPayment;
import com.tribunaltrack.compensation.domain.model.MacadSettlement;
import com.tribunaltrack.compensation.domain.repository.MacadInstrumentRepository;
import com.tribunaltrack.compensation.domain.repository.MacadServicingRepository;
import com.tribunaltrack.compensation.domain.vo.PaymentReconciliationStatus;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * MACAD servicing: payment/annuity records, bank evidence and reconciliation
 * (MACAD-001/002), plus maturity and final settlement (MACAD-003).
 *
 * <p>The application records reported bank evidence; it does not move money. A
 * final settlement is only allowed once every scheduled term is fully paid; no
 * maturity date, tenure or rate is hard-coded.
 */
@Service
public class MacadServicingService {

    private final MacadInstrumentRepository instruments;
    private final MacadServicingRepository servicing;
    private final CaseAccessService caseAccess;
    private final ApplicationEventPublisher events;

    public MacadServicingService(
            MacadInstrumentRepository instruments,
            MacadServicingRepository servicing,
            CaseAccessService caseAccess,
            ApplicationEventPublisher events) {
        this.instruments = instruments;
        this.servicing = servicing;
        this.caseAccess = caseAccess;
        this.events = events;
    }

    @Transactional
    public MacadPayment recordPayment(
            Long instrumentId, Integer termSequenceNo, Money amount, LocalDate paidOn, String bank,
            String bankReference, Long actor) {
        MacadInstrument instrument = requireInstrument(instrumentId);
        caseAccess.requireCase(instrument.caseId());
        if (termSequenceNo != null && instrument.terms().stream()
                .noneMatch(term -> term.sequenceNo() == termSequenceNo)) {
            throw new ValidationException("No scheduled term with sequence " + termSequenceNo
                    + " on instrument " + instrumentId);
        }
        if (bankReference != null && !bankReference.isBlank()
                && servicing.existsPaymentByInstrumentIdAndBankReference(instrumentId, bankReference.trim())) {
            throw new ValidationException("A payment with bank reference " + bankReference
                    + " already exists for this instrument");
        }
        MacadPayment saved = servicing.savePayment(MacadPayment.record(
                instrumentId, instrument.caseId(), instrument.awardId(), termSequenceNo, amount,
                paidOn, bank, bankReference, actor));
        events.publishEvent(new MacadPaymentRecordedEvent(
                saved.id(), saved.instrumentId(), saved.caseId()));
        return saved;
    }

    @Transactional(readOnly = true)
    public MacadPayment getPayment(Long paymentId) {
        MacadPayment payment = servicing.findPaymentById(paymentId)
                .orElseThrow(() -> ResourceNotFoundException.of("MacadPayment", paymentId));
        caseAccess.requireCaseRead(payment.caseId());
        return payment;
    }

    @Transactional(readOnly = true)
    public List<MacadPayment> listPayments(Long instrumentId) {
        MacadInstrument instrument = requireInstrument(instrumentId);
        caseAccess.requireCaseRead(instrument.caseId());
        return servicing.findPaymentsByInstrumentId(instrumentId);
    }

    @Transactional
    public MacadReconciliation reconcile(Long instrumentId) {
        MacadInstrument instrument = requireInstrument(instrumentId);
        caseAccess.requireCase(instrument.caseId());
        List<MacadPayment> payments = servicing.findPaymentsByInstrumentId(instrumentId);
        Money paidTotal = payments.stream().map(MacadPayment::amount).reduce(Money.zero(), Money::add);

        List<TermReconciliation> terms = new ArrayList<>();
        int matched = 0;
        int partial = 0;
        int overpaid = 0;
        int unmatched = 0;
        for (MacadInstrumentTerm term : instrument.terms()) {
            Money termPaid = payments.stream()
                    .filter(p -> p.termSequenceNo() != null && p.termSequenceNo() == term.sequenceNo())
                    .map(MacadPayment::amount)
                    .reduce(Money.zero(), Money::add);
            int comparison = termPaid.amount().compareTo(term.amount().amount());
            terms.add(new TermReconciliation(term.sequenceNo(), term.dueDate(), term.amount(), termPaid, comparison));
        }
        for (MacadPayment payment : payments) {
            PaymentReconciliationStatus status;
            String note;
            if (payment.termSequenceNo() == null) {
                status = PaymentReconciliationStatus.UNMATCHED;
                note = "No scheduled term linked to this payment";
                unmatched++;
            } else {
                Optional<TermReconciliation> term = terms.stream()
                        .filter(t -> t.sequenceNo() == payment.termSequenceNo())
                        .findFirst();
                if (term.isEmpty()) {
                    status = PaymentReconciliationStatus.UNMATCHED;
                    note = "Linked term is not on this schedule";
                    unmatched++;
                } else if (term.get().comparison() == 0) {
                    status = PaymentReconciliationStatus.MATCHED;
                    note = "Instalment fully paid";
                    matched++;
                } else if (term.get().comparison() < 0) {
                    status = PaymentReconciliationStatus.PARTIAL;
                    note = "Instalment partly paid";
                    partial++;
                } else {
                    status = PaymentReconciliationStatus.OVERPAID;
                    note = "Instalment overpaid";
                    overpaid++;
                }
            }
            payment.markReconciled(status, note);
            servicing.savePayment(payment);
        }
        Money scheduledTotal = instrument.terms().stream()
                .map(MacadInstrumentTerm::amount)
                .reduce(Money.zero(), Money::add);
        return new MacadReconciliation(scheduledTotal, paidTotal, matched, partial, overpaid, unmatched, terms);
    }

    @Transactional
    public MaturitySummary maturity(Long instrumentId) {
        MacadInstrument instrument = requireInstrument(instrumentId);
        caseAccess.requireCaseRead(instrument.caseId());
        List<MacadPayment> payments = servicing.findPaymentsByInstrumentId(instrumentId);
        boolean allFullyPaid = instrument.terms().stream().allMatch(term -> {
            Money termPaid = payments.stream()
                    .filter(p -> p.termSequenceNo() != null && p.termSequenceNo() == term.sequenceNo())
                    .map(MacadPayment::amount)
                    .reduce(Money.zero(), Money::add);
            return termPaid.amount().compareTo(term.amount().amount()) >= 0;
        });
        Money scheduledTotal = instrument.terms().stream()
                .map(MacadInstrumentTerm::amount)
                .reduce(Money.zero(), Money::add);
        Money paidTotal = payments.stream().map(MacadPayment::amount).reduce(Money.zero(), Money::add);
        LocalDate maturityDate = instrument.terms().stream()
                .map(MacadInstrumentTerm::dueDate)
                .max(LocalDate::compareTo)
                .orElse(null);
        Optional<MacadSettlement> settlement = servicing.findSettlementByInstrumentId(instrumentId);
        return new MaturitySummary(
                instrumentId, instrument.caseId(), scheduledTotal, paidTotal, maturityDate,
                allFullyPaid, settlement.orElse(null));
    }

    @Transactional
    public MacadSettlement finalizeMaturity(
            Long instrumentId, LocalDate settledOn, String note, Long actor) {
        MaturitySummary summary = maturity(instrumentId);
        if (!summary.fullyPaid()) {
            throw new ValidationException(
                    "A MACAD instrument can only be settled once every scheduled term is fully paid");
        }
        if (servicing.findSettlementByInstrumentId(instrumentId).isPresent()) {
            throw new ValidationException("Instrument " + instrumentId + " is already settled");
        }
        MacadInstrument instrument = requireInstrument(instrumentId);
        MacadSettlement saved = servicing.saveSettlement(MacadSettlement.record(
                instrumentId, instrument.caseId(), instrument.awardId(), settledOn,
                summary.scheduledTotal(), summary.paidTotal(), note, actor));
        events.publishEvent(new MacadMaturedSettledEvent(instrumentId, instrument.caseId()));
        return saved;
    }

    private MacadInstrument requireInstrument(Long instrumentId) {
        return instruments.findById(instrumentId)
                .orElseThrow(() -> ResourceNotFoundException.of("MacadInstrument", instrumentId));
    }

    /** Per-term reconciliation line. {@code comparison} is -1, 0 or +1. */
    public record TermReconciliation(
            int sequenceNo, LocalDate dueDate, Money scheduledAmount, Money paidAmount, int comparison) {
    }

    /** Result of a MACAD reconciliation run. */
    public record MacadReconciliation(
            Money scheduledTotal,
            Money paidTotal,
            int matchedCount,
            int partialCount,
            int overpaidCount,
            int unmatchedCount,
            List<TermReconciliation> terms) {
    }

    /** Maturity/settlement state of an instrument (MACAD-003). */
    public record MaturitySummary(
            Long instrumentId,
            Long caseId,
            Money scheduledTotal,
            Money paidTotal,
            LocalDate maturityDate,
            boolean fullyPaid,
            MacadSettlement settlement) {
    }
}
