package com.tribunaltrack.desktop.api.cases.dto;

/**
 * Request body for {@code POST /api/v1/cases/{caseId}/participants}. Mirrors the backend
 * {@code caseregistry.api.dto.CreateParticipantRequest}: a user id plus a participant role.
 * {@code insurancePolicyId} is only meaningful for an INSURER assignment; {@code personId}
 * binds an OWNER/CLAIMANT account to the pre-registered stakeholder record it realizes.
 */
public record CreateParticipantRequest(
        Long userId,
        String participantRole,
        Long insurancePolicyId,
        Long personId) {

    public static CreateParticipantRequest stakeholder(long userId, String participantRole) {
        return new CreateParticipantRequest(userId, participantRole, null, null);
    }

    public static CreateParticipantRequest stakeholder(long userId, String participantRole,
                                                       long personId) {
        return new CreateParticipantRequest(userId, participantRole, null, personId);
    }
}
