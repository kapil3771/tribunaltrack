package com.tribunaltrack.caseregistry.domain.event;

import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.shared.event.DomainEvent;

/**
 * Published when a statutory case participant is explicitly assigned (Patch E0).
 * Carries the actor so the audit trail records who granted the access and the
 * policy (for {@code INSURER} links) the assignment is scoped to.
 */
public final class CaseParticipantAssignedEvent extends DomainEvent {

    private final Long participantId;
    private final Long caseId;
    private final Long userId;
    private final ParticipantRole participantRole;
    private final Long insurancePolicyId;
    private final Long actorUserId;

    public CaseParticipantAssignedEvent(
            Long participantId,
            Long caseId,
            Long userId,
            ParticipantRole participantRole,
            Long insurancePolicyId,
            Long actorUserId) {
        this.participantId = participantId;
        this.caseId = caseId;
        this.userId = userId;
        this.participantRole = participantRole;
        this.insurancePolicyId = insurancePolicyId;
        this.actorUserId = actorUserId;
    }

    public Long participantId() {
        return participantId;
    }

    public Long caseId() {
        return caseId;
    }

    public Long userId() {
        return userId;
    }

    public ParticipantRole participantRole() {
        return participantRole;
    }

    public Long insurancePolicyId() {
        return insurancePolicyId;
    }

    public Long actorUserId() {
        return actorUserId;
    }
}
