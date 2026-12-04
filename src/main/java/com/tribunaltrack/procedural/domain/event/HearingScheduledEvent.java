package com.tribunaltrack.procedural.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/** Published when a hearing is scheduled. */
public final class HearingScheduledEvent extends DomainEvent {

    private final Long hearingId;
    private final Long caseId;
    private final String purpose;

    public HearingScheduledEvent(Long hearingId, Long caseId, String purpose) {
        this.hearingId = hearingId;
        this.caseId = caseId;
        this.purpose = purpose;
    }

    public Long hearingId() {
        return hearingId;
    }

    public Long caseId() {
        return caseId;
    }

    public String purpose() {
        return purpose;
    }
}
