package com.tribunaltrack.caseregistry.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request to explicitly assign a statutory case participant (Patch E0).
 * {@code personId} optionally binds the account to a pre-registered stakeholder
 * record on the same case; when present the association is verified.
 */
public record CreateParticipantRequest(
        @NotNull Long userId,
        @NotBlank String participantRole,
        Long insurancePolicyId,
        Long personId) {
}
