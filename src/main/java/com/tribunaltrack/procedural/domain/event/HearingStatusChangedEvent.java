package com.tribunaltrack.procedural.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/** Published when a hearing is rescheduled, held, adjourned or cancelled. */
public final class HearingStatusChangedEvent extends DomainEvent {

    private final Long hearingId;
    private final Long caseId;
    private final String transition;
    private final String status;

    public HearingStatusChangedEvent(Long hearingId, Long caseId, String transition, String status) {
        this.hearingId = hearingId;
        this.caseId = caseId;
        this.transition = transition;
        this.status = status;
    }

    public Long hearingId() {
        return hearingId;
    }

    public Long caseId() {
        return caseId;
    }

    public String transition() {
        return transition;
    }

    public String status() {
        return status;
    }
}
