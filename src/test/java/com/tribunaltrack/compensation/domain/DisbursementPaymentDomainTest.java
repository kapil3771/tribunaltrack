package com.tribunaltrack.compensation.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.tribunaltrack.compensation.domain.model.DisbursementPayment;
import com.tribunaltrack.compensation.domain.model.MacadPayment;
import com.tribunaltrack.compensation.domain.vo.PaymentMethod;
import com.tribunaltrack.compensation.domain.vo.PaymentReconciliationStatus;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DisbursementPaymentDomainTest {

    private static final LocalDate D = LocalDate.of(2026, 3, 15);

    @Test
    void paymentAmountMustBePositiveAndDefaultsToRecorded() {
        assertThrows(ValidationException.class, () -> DisbursementPayment.record(
                1L, 2L, null, "X", Money.zero(), D, "Payer", PaymentMethod.NEFT, null, 100L));
        DisbursementPayment payment = DisbursementPayment.record(
                1L, 2L, null, "X", Money.inr(5), D, "Payer", PaymentMethod.NEFT, null, 100L);
        assertEquals(PaymentReconciliationStatus.RECORDED, payment.status());
    }

    @Test
    void reconciliationRejectsRecordedAsAnOutcome() {
        DisbursementPayment payment = DisbursementPayment.record(
                1L, 2L, null, "X", Money.inr(5), D, "Payer", PaymentMethod.NEFT, null, 100L);
        assertThrows(ValidationException.class,
                () -> payment.markReconciled(PaymentReconciliationStatus.RECORDED, "no"));
        payment.markReconciled(PaymentReconciliationStatus.UNMATCHED, "no claimant");
        assertEquals(PaymentReconciliationStatus.UNMATCHED, payment.status());
    }

    @Test
    void macadPaymentValidatesTermSequenceAndAmount() {
        assertThrows(ValidationException.class, () -> MacadPayment.record(
                1L, 2L, 3L, 0, Money.inr(5), D, "Bank", null, 100L));
        assertThrows(ValidationException.class, () -> MacadPayment.record(
                1L, 2L, 3L, 1, Money.zero(), D, "Bank", null, 100L));
        MacadPayment payment = MacadPayment.record(
                1L, 2L, 3L, 1, Money.inr(5), D, "Bank", "REF-1", 100L);
        assertEquals(1, payment.termSequenceNo());
    }
}
