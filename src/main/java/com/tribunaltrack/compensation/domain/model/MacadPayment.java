package com.tribunaltrack.compensation.domain.model;

import com.tribunaltrack.compensation.domain.vo.PaymentReconciliationStatus;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A payment/annuity record against a MACAD instrument (MACAD-001), with the
 * bank evidence reference (MACAD-002). Reconciliation status is derived by a
 * reconciliation run, never supplied by the caller.
 */
public final class MacadPayment {

    private static final int BANK_MAX = 200;
    private static final int REFERENCE_MAX = 200;
    private static final int NOTE_MAX = 1000;

    private final Long id;
    private final Long instrumentId;
    private final Long caseId;
    private final Long awardId;
    private final Integer termSequenceNo;
    private final Money amount;
    private final LocalDate paidOn;
    private final String bank;
    private final String bankReference;
    private final Long recordedBy;
    private final Instant createdAt;

    private PaymentReconciliationStatus status;
    private String reconciliationNote;

    private MacadPayment(
            Long id, Long instrumentId, Long caseId, Long awardId, Integer termSequenceNo,
            Money amount, LocalDate paidOn, String bank, String bankReference,
            PaymentReconciliationStatus status, String reconciliationNote, Long recordedBy,
            Instant createdAt) {
        if (instrumentId == null || caseId == null || awardId == null) {
            throw new ValidationException("A MACAD payment must reference an instrument, case and award");
        }
        if (amount == null || amount.isNegative() || amount.isZero()) {
            throw new ValidationException("A MACAD payment amount must be positive");
        }
        if (paidOn == null) {
            throw new ValidationException("A MACAD payment date is required");
        }
        if (termSequenceNo != null && termSequenceNo < 1) {
            throw new ValidationException("A term sequence number must be at least 1");
        }
        this.id = id;
        this.instrumentId = instrumentId;
        this.caseId = caseId;
        this.awardId = awardId;
        this.termSequenceNo = termSequenceNo;
        if (amount == null) {
            throw new ValidationException("A MACAD payment amount is required");
        }
        this.amount = amount;
        this.paidOn = paidOn;
        this.bank = optional(bank, BANK_MAX, "Bank");
        this.bankReference = optional(bankReference, REFERENCE_MAX, "Bank reference");
        this.status = status == null ? PaymentReconciliationStatus.RECORDED : status;
        this.reconciliationNote = optional(reconciliationNote, NOTE_MAX, "Reconciliation note");
        this.recordedBy = recordedBy;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
    }

    public static MacadPayment record(
            Long instrumentId, Long caseId, Long awardId, Integer termSequenceNo, Money amount,
            LocalDate paidOn, String bank, String bankReference, Long actor) {
        return new MacadPayment(null, instrumentId, caseId, awardId, termSequenceNo, amount, paidOn,
                bank, bankReference, PaymentReconciliationStatus.RECORDED, null, actor, Instant.now());
    }

    public static MacadPayment rehydrate(
            Long id, Long instrumentId, Long caseId, Long awardId, Integer termSequenceNo,
            Money amount, LocalDate paidOn, String bank, String bankReference,
            PaymentReconciliationStatus status, String reconciliationNote, Long recordedBy,
            Instant createdAt) {
        return new MacadPayment(id, instrumentId, caseId, awardId, termSequenceNo, amount, paidOn,
                bank, bankReference, status, reconciliationNote, recordedBy, createdAt);
    }

    public void markReconciled(PaymentReconciliationStatus status, String note) {
        if (status == null || status == PaymentReconciliationStatus.RECORDED) {
            throw new ValidationException("A reconciliation run must assign a reconciled status");
        }
        this.status = status;
        this.reconciliationNote = optional(note, NOTE_MAX, "Reconciliation note");
    }

    private static String optional(String value, int max, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new ValidationException(label + " must not exceed " + max + " characters");
        }
        return trimmed;
    }

    public Long id() {
        return id;
    }

    public Long instrumentId() {
        return instrumentId;
    }

    public Long caseId() {
        return caseId;
    }

    public Long awardId() {
        return awardId;
    }

    public Integer termSequenceNo() {
        return termSequenceNo;
    }

    public Money amount() {
        return amount;
    }

    public LocalDate paidOn() {
        return paidOn;
    }

    public String bank() {
        return bank;
    }

    public String bankReference() {
        return bankReference;
    }

    public PaymentReconciliationStatus status() {
        return status;
    }

    public String reconciliationNote() {
        return reconciliationNote;
    }

    public Long recordedBy() {
        return recordedBy;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
