package com.tribunaltrack.workflow.domain.event;

import com.tribunaltrack.caseregistry.domain.vo.ClosureBasis;
import com.tribunaltrack.shared.event.DomainEvent;
import java.time.Instant;

/** Published when a case is closed for a recorded basis and evidence/order reference. */
public final class CaseClosedEvent extends DomainEvent {

    private final Long caseId;
    private final ClosureBasis basis;
    private final String evidenceReference;
    private final Instant closedAt;

    public CaseClosedEvent(Long caseId, ClosureBasis basis, String evidenceReference, Instant closedAt) {
        this.caseId = caseId;
        this.basis = basis;
        this.evidenceReference = evidenceReference;
        this.closedAt = closedAt;
    }

    public Long caseId() {
        return caseId;
    }

    public ClosureBasis basis() {
        return basis;
    }

    public String evidenceReference() {
        return evidenceReference;
    }

    public Instant closedAt() {
        return closedAt;
    }
}
