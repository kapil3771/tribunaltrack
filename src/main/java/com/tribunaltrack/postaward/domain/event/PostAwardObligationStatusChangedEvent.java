package com.tribunaltrack.postaward.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/**
 * Published when an obligation transitions (SUBMITTED / COMPLETED / CANCELLED).
 * The transition name and resulting status are audited.
 */
public final class PostAwardObligationStatusChangedEvent extends DomainEvent {

    private final Long obligationId;
    private final Long caseId;
    private final String transition;
    private final String status;

    public PostAwardObligationStatusChangedEvent(
            Long obligationId, Long caseId, String transition, String status) {
        this.obligationId = obligationId;
        this.caseId = caseId;
        this.transition = transition;
        this.status = status;
    }

    public Long obligationId() {
        return obligationId;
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
