package com.tribunaltrack.compensation.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/** Published when a MACAD instrument's final settlement is recorded (MACAD-003). */
public final class MacadMaturedSettledEvent extends DomainEvent {

    private final Long instrumentId;
    private final Long caseId;

    public MacadMaturedSettledEvent(Long instrumentId, Long caseId) {
        this.instrumentId = instrumentId;
        this.caseId = caseId;
    }

    public Long instrumentId() {
        return instrumentId;
    }

    public Long caseId() {
        return caseId;
    }
}
