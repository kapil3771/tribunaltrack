package com.tribunaltrack.compensation.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/** Published when a disbursement payment evidence record is created. */
public final class DisbursementPaymentRecordedEvent extends DomainEvent {

    private final Long paymentId;
    private final Long awardId;
    private final Long caseId;

    public DisbursementPaymentRecordedEvent(Long paymentId, Long awardId, Long caseId) {
        this.paymentId = paymentId;
        this.awardId = awardId;
        this.caseId = caseId;
    }

    public Long paymentId() {
        return paymentId;
    }

    public Long awardId() {
        return awardId;
    }

    public Long caseId() {
        return caseId;
    }
}
