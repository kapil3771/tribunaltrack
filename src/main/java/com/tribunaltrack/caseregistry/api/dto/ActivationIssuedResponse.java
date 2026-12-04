package com.tribunaltrack.caseregistry.api.dto;

import com.tribunaltrack.caseregistry.app.StakeholderActivationService;
import java.time.Instant;

/** The one-time code is returned to the issuing staff member and never persisted in clear. */
public record ActivationIssuedResponse(
        Long activationId,
        String code,
        String username,
        String participantRole,
        Long caseId,
        Long personId,
        Instant expiresAt) {

    public static ActivationIssuedResponse from(StakeholderActivationService.Issued issued) {
        return new ActivationIssuedResponse(issued.activationId(), issued.code(), issued.username(),
                issued.participantRole(), issued.caseId(), issued.personId(), issued.expiresAt());
    }
}
