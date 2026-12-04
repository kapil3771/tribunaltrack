package com.tribunaltrack.compensation.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/**
 * Published when a MACAD instrument and its ordered schedule are recorded
 * (Decision C, first phase). Carries identifiers and the order reference.
 */
public final class MacadInstrumentRecordedEvent extends DomainEvent {

    private final Long instrumentId;
    private final Long caseId;
    private final Long awardId;
    private final String orderReference;
    private final int termCount;

    public MacadInstrumentRecordedEvent(
            Long instrumentId, Long caseId, Long awardId, String orderReference, int termCount) {
        this.instrumentId = instrumentId;
        this.caseId = caseId;
        this.awardId = awardId;
        this.orderReference = orderReference;
        this.termCount = termCount;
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

    public String orderReference() {
        return orderReference;
    }

    public int termCount() {
        return termCount;
    }
}
