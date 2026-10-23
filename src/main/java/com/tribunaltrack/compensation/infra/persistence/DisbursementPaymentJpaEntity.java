package com.tribunaltrack.compensation.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "disbursement_payments")
public class DisbursementPaymentJpaEntity extends BaseEntity {

    @Column(name = "award_id", nullable = false)
    Long awardId;

    @Column(name = "case_id", nullable = false)
    Long caseId;

    @Column(name = "recipient_person_id")
    Long recipientPersonId;

    @Column(name = "recipient_name", nullable = false, length = 300)
    String recipientName;

    @Column(nullable = false, precision = 19, scale = 2)
    BigDecimal amount;

    @Column(name = "paid_on", nullable = false)
    LocalDate paidOn;

    @Column(nullable = false, length = 200)
    String payer;

    @Column(name = "payment_method", nullable = false, length = 30)
    String paymentMethod;

    @Column(name = "payment_reference", length = 200)
    String paymentReference;

    @Column(nullable = false, length = 20)
    String status;

    @Column(name = "reconciliation_note", length = 1000)
    String reconciliationNote;

    @Column(name = "recorded_by")
    Long recordedBy;

    @Column(name="evidence_document_id") Long evidenceDocumentId;
    @Column(name="evidence_version_number") Integer evidenceVersionNumber;
    @Column(name="evidence_content_hash",length=64) String evidenceContentHash;
}
