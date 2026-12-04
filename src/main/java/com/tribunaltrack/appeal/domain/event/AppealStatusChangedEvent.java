package com.tribunaltrack.appeal.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/** Published when an appeal transition occurs (admit, stay, dispose, remand…). */
public final class AppealStatusChangedEvent extends DomainEvent {

    private final Long appealId;
    private final Long caseId;
    private final String transition;
    private final String status;

    public AppealStatusChangedEvent(Long appealId, Long caseId, String transition, String status) {
        this.appealId = appealId;
        this.caseId = caseId;
        this.transition = transition;
        this.status = status;
    }

    public Long appealId() {
        return appealId;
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
