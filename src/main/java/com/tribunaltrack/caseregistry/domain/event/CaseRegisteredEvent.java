package com.tribunaltrack.caseregistry.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/**
 * Published when a case is registered (Blueprint §9 audit; §3 Case Registry).
 * Carries the persisted case id and the FIR natural-key components for
 * downstream audit and workflow anchoring.
 */
public final class CaseRegisteredEvent extends DomainEvent {

    private final Long caseId;
    private final String firNumber;
    private final String policeStation;

    public CaseRegisteredEvent(Long caseId, String firNumber, String policeStation) {
        this.caseId = caseId;
        this.firNumber = firNumber;
        this.policeStation = policeStation;
    }

    public Long caseId() {
        return caseId;
    }

    public String firNumber() {
        return firNumber;
    }

    public String policeStation() {
        return policeStation;
    }
}
