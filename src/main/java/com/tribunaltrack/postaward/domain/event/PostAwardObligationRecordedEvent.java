package com.tribunaltrack.postaward.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/**
 * Published when a post-award obligation record is created. Carries identifiers
 * only; the audit consumer maps it to the recorded row.
 */
public final class PostAwardObligationRecordedEvent extends DomainEvent {

    private final Long obligationId;
    private final Long caseId;
    private final String category;

    public PostAwardObligationRecordedEvent(Long obligationId, Long caseId, String category) {
        this.obligationId = obligationId;
        this.caseId = caseId;
        this.category = category;
    }

    public Long obligationId() {
        return obligationId;
    }

    public Long caseId() {
        return caseId;
    }

    public String category() {
        return category;
    }
}
