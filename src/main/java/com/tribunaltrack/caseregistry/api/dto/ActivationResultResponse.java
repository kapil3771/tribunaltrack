package com.tribunaltrack.caseregistry.api.dto;

import com.tribunaltrack.caseregistry.app.StakeholderActivationService;

/** Result of a successful activation (no tokens are issued; the stakeholder then logs in). */
public record ActivationResultResponse(
        Long userId,
        String username,
        String participantRole,
        Long caseId) {

    public static ActivationResultResponse from(StakeholderActivationService.Activated activated) {
        return new ActivationResultResponse(activated.userId(), activated.username(),
                activated.participantRole(), activated.caseId());
    }
}
