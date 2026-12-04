package com.tribunaltrack.compensation.infra.persistence;

import com.tribunaltrack.compensation.domain.model.DisbursementPayment;
import com.tribunaltrack.compensation.domain.repository.DisbursementPaymentRepository;
import com.tribunaltrack.compensation.domain.vo.PaymentMethod;
import com.tribunaltrack.compensation.domain.vo.PaymentReconciliationStatus;
import com.tribunaltrack.shared.vo.Money;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class DisbursementPaymentPersistenceAdapter implements DisbursementPaymentRepository {

    private final DisbursementPaymentJpaRepository jpa;

    public DisbursementPaymentPersistenceAdapter(DisbursementPaymentJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public DisbursementPayment save(DisbursementPayment payment) {
        DisbursementPaymentJpaEntity entity = payment.id() == null
                ? new DisbursementPaymentJpaEntity() : jpa.findById(payment.id()).orElseThrow();
        entity.awardId = payment.awardId();
        entity.caseId = payment.caseId();
        entity.recipientPersonId = payment.recipientPersonId();
        entity.recipientName = payment.recipientName();
        entity.amount = payment.amount().amount();
        entity.paidOn = payment.paidOn();
        entity.payer = payment.payer();
        entity.paymentMethod = payment.method().name();
        entity.paymentReference = payment.paymentReference();
        entity.status = payment.status().name();
        entity.reconciliationNote = payment.reconciliationNote();
        entity.recordedBy = payment.recordedBy();
        entity.evidenceDocumentId = payment.evidence()==null?null:payment.evidence().documentId();
        entity.evidenceVersionNumber = payment.evidence()==null?null:payment.evidence().versionNumber();
        entity.evidenceContentHash = payment.evidence()==null?null:payment.evidence().contentHash();
        return toDomain(jpa.save(entity));
    }

    @Override
    public Optional<DisbursementPayment> findById(Long id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<DisbursementPayment> findByAwardId(Long awardId) {
        return jpa.findByAwardIdOrderByIdAsc(awardId).stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByAwardIdAndPaymentReference(Long awardId, String paymentReference) {
        return jpa.existsByAwardIdAndPaymentReference(awardId, paymentReference);
    }

    private DisbursementPayment toDomain(DisbursementPaymentJpaEntity entity) {
        return DisbursementPayment.rehydrate(
                entity.getId(), entity.awardId, entity.caseId, entity.recipientPersonId,
                entity.recipientName, Money.inr(entity.amount), entity.paidOn, entity.payer,
                PaymentMethod.valueOf(entity.paymentMethod), entity.paymentReference,
                PaymentReconciliationStatus.valueOf(entity.status), entity.reconciliationNote,
                entity.recordedBy, entity.getCreatedAt(),entity.evidenceDocumentId==null?null:
                new DisbursementPayment.Evidence(entity.evidenceDocumentId,entity.evidenceVersionNumber,entity.evidenceContentHash));
    }
}
