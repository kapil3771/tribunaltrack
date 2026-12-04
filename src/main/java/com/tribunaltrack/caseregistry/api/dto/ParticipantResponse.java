package com.tribunaltrack.caseregistry.api.dto;

import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import java.time.Instant;

/** Case-participant projection returned to clients. */
public record ParticipantResponse(
        Long id,
        Long caseId,
        Long userId,
        String participantRole,
        Long insurancePolicyId,
        Long personId,
        String verificationStatus,
        Long assignedBy,
        Instant assignedAt,
        Instant revokedAt,
        boolean active) {

    public static ParticipantResponse from(CaseParticipant participant) {
        return new ParticipantResponse(
                participant.id(),
                participant.caseId(),
                participant.userId(),
                participant.role().name(),
                participant.insurancePolicyId(),
                participant.personId(),
                participant.verificationStatus().name(),
                participant.assignedBy(),
                participant.assignedAt(),
                participant.revokedAt(),
                participant.isActive());
    }
}
