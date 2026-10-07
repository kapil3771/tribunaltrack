package com.tribunaltrack.compensation.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "macad_payments")
public class MacadPaymentJpaEntity extends BaseEntity {

    @Column(name = "instrument_id", nullable = false)
    Long instrumentId;

    @Column(name = "case_id", nullable = false)
    Long caseId;

    @Column(name = "award_id", nullable = false)
    Long awardId;

    @Column(name = "term_sequence_no")
    Integer termSequenceNo;

    @Column(nullable = false, precision = 19, scale = 2)
    BigDecimal amount;

    @Column(name = "paid_on", nullable = false)
    LocalDate paidOn;

    @Column(length = 200)
    String bank;

    @Column(name = "bank_reference", length = 200)
    String bankReference;

    @Column(nullable = false, length = 20)
    String status;

    @Column(name = "reconciliation_note", length = 1000)
    String reconciliationNote;

    @Column(name = "recorded_by")
    Long recordedBy;
}
