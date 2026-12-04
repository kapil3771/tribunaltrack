package com.tribunaltrack.procedural.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/** Published when evidence is placed on the case file. */
public final class EvidenceRecordedEvent extends DomainEvent {

    private final Long evidenceId;
    private final Long caseId;
    private final String evidenceType;

    public EvidenceRecordedEvent(Long evidenceId, Long caseId, String evidenceType) {
        this.evidenceId = evidenceId;
        this.caseId = caseId;
        this.evidenceType = evidenceType;
    }

    public Long evidenceId() {
        return evidenceId;
    }

    public Long caseId() {
        return caseId;
    }

    public String evidenceType() {
        return evidenceType;
    }
}
