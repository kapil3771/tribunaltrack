package com.tribunaltrack.compensation.api.dto;

import com.tribunaltrack.compensation.app.MacadServicingService.MacadReconciliation;
import com.tribunaltrack.compensation.app.MacadServicingService.MaturitySummary;
import com.tribunaltrack.compensation.app.MacadServicingService.TermReconciliation;
import com.tribunaltrack.compensation.domain.model.MacadPayment;
import com.tribunaltrack.compensation.domain.model.MacadSettlement;
import com.tribunaltrack.compensation.domain.vo.PaymentReconciliationStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Request/response payloads for MACAD servicing (MACAD-001/002/003). */
public final class MacadServicingDtos {

    private MacadServicingDtos() {
    }

    public record RecordMacadPaymentRequest(
            Integer termSequenceNo,
            @NotNull @DecimalMin(value = "0.01") BigDecimal amount,
            @NotNull LocalDate paidOn,
            @Size(max = 200) String bank,
            @Size(max = 200) String bankReference) {
    }

    public record SettleMacadRequest(
            @NotNull LocalDate settledOn,
            @Size(max = 1000) String note) {
    }

    public record MacadPaymentResponse(
            Long id,
            Long instrumentId,
            Long caseId,
            Long awardId,
            Integer termSequenceNo,
            BigDecimal amount,
            LocalDate paidOn,
            String bank,
            String bankReference,
            PaymentReconciliationStatus status,
            String reconciliationNote) {

        public static MacadPaymentResponse from(MacadPayment payment) {
            return new MacadPaymentResponse(payment.id(), payment.instrumentId(), payment.caseId(),
                    payment.awardId(), payment.termSequenceNo(), payment.amount().amount(),
                    payment.paidOn(), payment.bank(), payment.bankReference(), payment.status(),
                    payment.reconciliationNote());
        }
    }

    public record TermReconciliationResponse(
            int sequenceNo, LocalDate dueDate, BigDecimal scheduledAmount, BigDecimal paidAmount,
            int comparison) {

        static TermReconciliationResponse from(TermReconciliation term) {
            return new TermReconciliationResponse(term.sequenceNo(), term.dueDate(),
                    term.scheduledAmount().amount(), term.paidAmount().amount(), term.comparison());
        }
    }

    public record MacadReconciliationResponse(
            BigDecimal scheduledTotal,
            BigDecimal paidTotal,
            int matchedCount,
            int partialCount,
            int overpaidCount,
            int unmatchedCount,
            List<TermReconciliationResponse> terms) {

        public static MacadReconciliationResponse from(MacadReconciliation reconciliation) {
            return new MacadReconciliationResponse(reconciliation.scheduledTotal().amount(),
                    reconciliation.paidTotal().amount(), reconciliation.matchedCount(),
                    reconciliation.partialCount(), reconciliation.overpaidCount(),
                    reconciliation.unmatchedCount(),
                    reconciliation.terms().stream().map(TermReconciliationResponse::from).toList());
        }
    }

    public record SettlementResponse(
            Long id,
            Long instrumentId,
            LocalDate settledOn,
            BigDecimal totalScheduled,
            BigDecimal totalPaid,
            String note) {

        public static SettlementResponse from(MacadSettlement settlement) {
            return new SettlementResponse(settlement.id(), settlement.instrumentId(),
                    settlement.settledOn(), settlement.totalScheduled().amount(),
                    settlement.totalPaid().amount(), settlement.note());
        }
    }

    public record MaturityResponse(
            Long instrumentId,
            Long caseId,
            BigDecimal scheduledTotal,
            BigDecimal paidTotal,
            LocalDate maturityDate,
            boolean fullyPaid,
            SettlementResponse settlement) {

        public static MaturityResponse from(MaturitySummary summary) {
            return new MaturityResponse(summary.instrumentId(), summary.caseId(),
                    summary.scheduledTotal().amount(), summary.paidTotal().amount(),
                    summary.maturityDate(), summary.fullyPaid(),
                    summary.settlement() == null ? null : SettlementResponse.from(summary.settlement()));
        }
    }
}
