package com.tribunaltrack.compensation.domain.model;

import com.tribunaltrack.compensation.domain.vo.PaymentMethod;
import com.tribunaltrack.compensation.domain.vo.PaymentReconciliationStatus;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Payment evidence reported by a payer against an award (DISB-001). The
 * application records and reconciles evidence; it never transfers money. The
 * reconciliation status is derived by a reconciliation run, not supplied by the
 * caller.
 */
public final class DisbursementPayment {

    private static final int NAME_MAX = 300;
    private static final int PAYER_MAX = 200;
    private static final int REFERENCE_MAX = 200;
    private static final int NOTE_MAX = 1000;

    private final Long id;
    private final Long awardId;
    private final Long caseId;
    private final Long recipientPersonId;
    private final String recipientName;
    private final Money amount;
    private final LocalDate paidOn;
    private final String payer;
    private final PaymentMethod method;
    private final String paymentReference;
    private final Long recordedBy;
    private final Instant createdAt;

    private PaymentReconciliationStatus status;
    private String reconciliationNote;
    public record Evidence(Long documentId, int versionNumber, String contentHash) {
        public Evidence {
            if (documentId == null || versionNumber <= 0 || contentHash == null || contentHash.isBlank()) {
                throw new ValidationException("Payment evidence requires a document, positive version and content hash");
            }
        }
    }
    private Evidence evidence;

    private DisbursementPayment(
            Long id, Long awardId, Long caseId, Long recipientPersonId, String recipientName,
            Money amount, LocalDate paidOn, String payer, PaymentMethod method, String paymentReference,
            PaymentReconciliationStatus status, String reconciliationNote, Long recordedBy,
            Instant createdAt) {
        if (awardId == null || caseId == null) {
            throw new ValidationException("A payment must belong to an award and case");
        }
        if (amount == null || amount.isNegative() || amount.isZero()) {
            throw new ValidationException("A payment amount must be positive");
        }
        if (paidOn == null) {
            throw new ValidationException("A payment date is required");
        }
        if (method == null) {
            throw new ValidationException("A payment method is required");
        }
        this.id = id;
        this.awardId = awardId;
        this.caseId = caseId;
        this.recipientPersonId = recipientPersonId;
        this.recipientName = requireText(recipientName, "Recipient name", NAME_MAX);
        this.amount = amount;
        this.paidOn = paidOn;
        this.payer = requireText(payer, "Payer", PAYER_MAX);
        this.method = method;
        this.paymentReference = optional(paymentReference, REFERENCE_MAX, "Payment reference");
        this.status = status == null ? PaymentReconciliationStatus.RECORDED : status;
        this.reconciliationNote = optional(reconciliationNote, NOTE_MAX, "Reconciliation note");
        this.recordedBy = recordedBy;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
    }

    public static DisbursementPayment record(
            Long awardId, Long caseId, Long recipientPersonId, String recipientName, Money amount,
            LocalDate paidOn, String payer, PaymentMethod method, String paymentReference,
            Long actor) {
        return new DisbursementPayment(null, awardId, caseId, recipientPersonId, recipientName,
                amount, paidOn, payer, method, paymentReference,
                PaymentReconciliationStatus.RECORDED, null, actor, Instant.now());
    }

    public static DisbursementPayment rehydrate(
            Long id, Long awardId, Long caseId, Long recipientPersonId, String recipientName,
            Money amount, LocalDate paidOn, String payer, PaymentMethod method, String paymentReference,
            PaymentReconciliationStatus status, String reconciliationNote, Long recordedBy,
            Instant createdAt) {
        return new DisbursementPayment(id, awardId, caseId, recipientPersonId, recipientName, amount,
                paidOn, payer, method, paymentReference, status, reconciliationNote, recordedBy, createdAt);
    }

    public DisbursementPayment withEvidence(Evidence evidence) {
        if (id != null) throw new ValidationException("Recorded payment evidence is immutable");
        this.evidence = evidence; return this;
    }
    public static DisbursementPayment rehydrate(Long id, Long awardId, Long caseId, Long recipientPersonId,
            String recipientName, Money amount, LocalDate paidOn, String payer, PaymentMethod method,
            String reference, PaymentReconciliationStatus status, String note, Long recordedBy, Instant createdAt,
            Evidence evidence) {
        var payment=rehydrate(id,awardId,caseId,recipientPersonId,recipientName,amount,paidOn,payer,method,reference,
                status,note,recordedBy,createdAt); payment.evidence=evidence; return payment;
    }
    public Evidence evidence() { return evidence; }

    public void markReconciled(PaymentReconciliationStatus status, String note) {
        if (status == null || status == PaymentReconciliationStatus.RECORDED) {
            throw new ValidationException("A reconciliation run must assign a reconciled status");
        }
        this.status = status;
        this.reconciliationNote = optional(note, NOTE_MAX, "Reconciliation note");
    }

    private static String requireText(String value, String label, int max) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + " is required");
        }
        return bound(value.trim(), label, max);
    }

    private static String optional(String value, int max, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return bound(value.trim(), label, max);
    }

    private static String bound(String value, String label, int max) {
        if (value.length() > max) {
            throw new ValidationException(label + " must not exceed " + max + " characters");
        }
        return value;
    }

    public Long id() {
        return id;
    }

    public Long awardId() {
        return awardId;
    }

    public Long caseId() {
        return caseId;
    }

    public Long recipientPersonId() {
        return recipientPersonId;
    }

    public String recipientName() {
        return recipientName;
    }

    public Money amount() {
        return amount;
    }

    public LocalDate paidOn() {
        return paidOn;
    }

    public String payer() {
        return payer;
    }

    public PaymentMethod method() {
        return method;
    }

    public String paymentReference() {
        return paymentReference;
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
