package com.tribunaltrack.compensation.infra.persistence;

import com.tribunaltrack.compensation.domain.model.MacadPayment;
import com.tribunaltrack.compensation.domain.model.MacadSettlement;
import com.tribunaltrack.compensation.domain.repository.MacadServicingRepository;
import com.tribunaltrack.compensation.domain.vo.PaymentReconciliationStatus;
import com.tribunaltrack.shared.vo.Money;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class MacadServicingPersistenceAdapter implements MacadServicingRepository {

    private final MacadPaymentJpaRepository payments;
    private final MacadSettlementJpaRepository settlements;

    public MacadServicingPersistenceAdapter(
            MacadPaymentJpaRepository payments, MacadSettlementJpaRepository settlements) {
        this.payments = payments;
        this.settlements = settlements;
    }

    @Override
    public MacadPayment savePayment(MacadPayment payment) {
        MacadPaymentJpaEntity entity = payment.id() == null
                ? new MacadPaymentJpaEntity() : payments.findById(payment.id()).orElseThrow();
        entity.instrumentId = payment.instrumentId();
        entity.caseId = payment.caseId();
        entity.awardId = payment.awardId();
        entity.termSequenceNo = payment.termSequenceNo();
        entity.amount = payment.amount().amount();
        entity.paidOn = payment.paidOn();
        entity.bank = payment.bank();
        entity.bankReference = payment.bankReference();
        entity.status = payment.status().name();
        entity.reconciliationNote = payment.reconciliationNote();
        entity.recordedBy = payment.recordedBy();
        return toDomain(payments.save(entity));
    }

    @Override
    public Optional<MacadPayment> findPaymentById(Long id) {
        return payments.findById(id).map(this::toDomain);
    }

    @Override
    public List<MacadPayment> findPaymentsByInstrumentId(Long instrumentId) {
        return payments.findByInstrumentIdOrderByIdAsc(instrumentId).stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsPaymentByInstrumentIdAndBankReference(Long instrumentId, String bankReference) {
        return payments.existsByInstrumentIdAndBankReference(instrumentId, bankReference);
    }

    @Override
    public MacadSettlement saveSettlement(MacadSettlement settlement) {
        MacadSettlementJpaEntity entity = settlement.id() == null
                ? new MacadSettlementJpaEntity() : settlements.findById(settlement.id()).orElseThrow();
        entity.instrumentId = settlement.instrumentId();
        entity.caseId = settlement.caseId();
        entity.awardId = settlement.awardId();
        entity.settledOn = settlement.settledOn();
        entity.totalScheduled = settlement.totalScheduled().amount();
        entity.totalPaid = settlement.totalPaid().amount();
        entity.note = settlement.note();
        entity.recordedBy = settlement.recordedBy();
        entity = settlements.save(entity);
        return new MacadSettlement(entity.getId(), entity.instrumentId, entity.caseId, entity.awardId,
                entity.settledOn, Money.inr(entity.totalScheduled), Money.inr(entity.totalPaid),
                entity.note, entity.recordedBy, entity.getCreatedAt());
    }

    @Override
    public Optional<MacadSettlement> findSettlementByInstrumentId(Long instrumentId) {
        return settlements.findByInstrumentId(instrumentId).map(entity -> new MacadSettlement(
                entity.getId(), entity.instrumentId, entity.caseId, entity.awardId, entity.settledOn,
                Money.inr(entity.totalScheduled), Money.inr(entity.totalPaid), entity.note,
                entity.recordedBy, entity.getCreatedAt()));
    }

    private MacadPayment toDomain(MacadPaymentJpaEntity entity) {
        return MacadPayment.rehydrate(
                entity.getId(), entity.instrumentId, entity.caseId, entity.awardId,
                entity.termSequenceNo, Money.inr(entity.amount), entity.paidOn, entity.bank,
                entity.bankReference, PaymentReconciliationStatus.valueOf(entity.status),
                entity.reconciliationNote, entity.recordedBy, entity.getCreatedAt());
    }
}
