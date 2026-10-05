package com.tribunaltrack.caseregistry.domain.event;

import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.shared.event.DomainEvent;

/**
 * Published when a statutory case-participant assignment is revoked (Patch E0).
 */
public final class CaseParticipantRevokedEvent extends DomainEvent {

    private final Long participantId;
    private final Long caseId;
    private final Long userId;
    private final ParticipantRole participantRole;
    private final Long actorUserId;

    public CaseParticipantRevokedEvent(
            Long participantId,
            Long caseId,
            Long userId,
            ParticipantRole participantRole,
            Long actorUserId) {
        this.participantId = participantId;
        this.caseId = caseId;
        this.userId = userId;
        this.participantRole = participantRole;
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

    public Long actorUserId() {
        return actorUserId;
    }
}
