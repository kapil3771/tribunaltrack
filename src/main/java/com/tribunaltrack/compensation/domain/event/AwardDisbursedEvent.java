package com.tribunaltrack.compensation.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/**
 * Published after a fully-deposited award has been allocated to its claimants in
 * full (Patch F). Carries only identifiers; the audit consumer maps it to the
 * award record.
 */
public final class AwardDisbursedEvent extends DomainEvent {
    private final Long awardId;
    private final Long caseId;

    public AwardDisbursedEvent(Long awardId, Long caseId) {
        this.awardId = awardId;
        this.caseId = caseId;
    }

    public Long awardId() { return awardId; }
    public Long caseId() { return caseId; }
}
