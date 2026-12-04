package com.tribunaltrack.compensation.api.dto;

import com.tribunaltrack.compensation.app.PaymentEvidenceService.ClaimantReconciliation;
import com.tribunaltrack.compensation.app.PaymentEvidenceService.ReconciliationSummary;
import com.tribunaltrack.compensation.domain.model.DisbursementPayment;
import com.tribunaltrack.compensation.domain.vo.PaymentMethod;
import com.tribunaltrack.compensation.domain.vo.PaymentReconciliationStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Request/response payloads for disbursement payment evidence and reconciliation. */
public final class PaymentDtos {

    private PaymentDtos() {
    }

    public record RecordPaymentRequest(
            Long recipientPersonId,
            @NotBlank @Size(max = 300) String recipientName,
            @NotNull @DecimalMin(value = "0.01") BigDecimal amount,
            @NotNull LocalDate paidOn,
            @NotBlank @Size(max = 200) String payer,
            @NotNull PaymentMethod paymentMethod,
            @Size(max = 200) String paymentReference, Long evidenceDocumentId, Integer evidenceVersionNumber) {
    }

    public record PaymentResponse(
            Long id,
            Long awardId,
            Long caseId,
            Long recipientPersonId,
            String recipientName,
            BigDecimal amount,
            LocalDate paidOn,
            String payer,
            PaymentMethod method,
            String paymentReference,
            PaymentReconciliationStatus status,
            String reconciliationNote, DisbursementPayment.Evidence evidence) {

        public static PaymentResponse from(DisbursementPayment payment) {
            return new PaymentResponse(payment.id(), payment.awardId(), payment.caseId(),
                    payment.recipientPersonId(), payment.recipientName(), payment.amount().amount(),
                    payment.paidOn(), payment.payer(), payment.method(), payment.paymentReference(),
                    payment.status(), payment.reconciliationNote(),payment.evidence());
        }
    }

    public record ClaimantReconciliationResponse(
            Long claimantPersonId, BigDecimal releasedAmount, BigDecimal paidAmount, int comparison) {

        static ClaimantReconciliationResponse from(ClaimantReconciliation line) {
            return new ClaimantReconciliationResponse(line.claimantPersonId(),
                    line.releasedAmount().amount(), line.paidAmount().amount(), line.comparison());
        }
    }

    public record ReconciliationResponse(
            BigDecimal expectedReleased,
            BigDecimal totalPaid,
            BigDecimal evidencedPaid,
            int paymentCount,
            int matchedCount,
            int partialCount,
            int overpaidCount,
            int unmatchedCount,
            List<ClaimantReconciliationResponse> claimants) {

        public static ReconciliationResponse from(ReconciliationSummary summary) {
            return new ReconciliationResponse(summary.expectedReleased().amount(),
                    summary.totalPaid().amount(),summary.evidencedPaid().amount(), summary.paymentCount(), summary.matchedCount(),
                    summary.partialCount(), summary.overpaidCount(), summary.unmatchedCount(),
                    summary.claimants().stream().map(ClaimantReconciliationResponse::from).toList());
        }
    }
}
