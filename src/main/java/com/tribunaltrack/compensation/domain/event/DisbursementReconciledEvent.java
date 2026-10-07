package com.tribunaltrack.compensation.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/** Published after a reconciliation run over an award's recorded payments. */
public final class DisbursementReconciledEvent extends DomainEvent {

    private final Long awardId;
    private final Long caseId;
    private final int paymentCount;
    private final int unmatchedCount;

    public DisbursementReconciledEvent(Long awardId, Long caseId, int paymentCount, int unmatchedCount) {
        this.awardId = awardId;
        this.caseId = caseId;
        this.paymentCount = paymentCount;
        this.unmatchedCount = unmatchedCount;
    }

    public Long awardId() {
        return awardId;
    }

    public Long caseId() {
        return caseId;
    }

    public int paymentCount() {
        return paymentCount;
    }

    public int unmatchedCount() {
        return unmatchedCount;
    }
}
