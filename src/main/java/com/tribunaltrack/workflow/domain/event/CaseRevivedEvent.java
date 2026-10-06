package com.tribunaltrack.workflow.domain.event;

import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.shared.event.DomainEvent;
import java.time.Instant;

/** Published when a closed case is revived with an order reference. */
public final class CaseRevivedEvent extends DomainEvent {

    private final Long caseId;
    private final CaseStatus restoredStatus;
    private final String orderReference;
    private final Instant revivedAt;

    public CaseRevivedEvent(
            Long caseId, CaseStatus restoredStatus, String orderReference, Instant revivedAt) {
        this.caseId = caseId;
        this.restoredStatus = restoredStatus;
        this.orderReference = orderReference;
        this.revivedAt = revivedAt;
    }

    public Long caseId() {
        return caseId;
    }

    public CaseStatus restoredStatus() {
        return restoredStatus;
    }

    public String orderReference() {
        return orderReference;
    }

    public Instant revivedAt() {
        return revivedAt;
    }
}
