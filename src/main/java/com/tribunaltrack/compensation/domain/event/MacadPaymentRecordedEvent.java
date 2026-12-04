package com.tribunaltrack.compensation.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/** Published when a MACAD payment/annuity record is created. */
public final class MacadPaymentRecordedEvent extends DomainEvent {

    private final Long paymentId;
    private final Long instrumentId;
    private final Long caseId;

    public MacadPaymentRecordedEvent(Long paymentId, Long instrumentId, Long caseId) {
        this.paymentId = paymentId;
        this.instrumentId = instrumentId;
        this.caseId = caseId;
    }

    public Long paymentId() {
        return paymentId;
    }

    public Long instrumentId() {
        return instrumentId;
    }

    public Long caseId() {
        return caseId;
    }
}
