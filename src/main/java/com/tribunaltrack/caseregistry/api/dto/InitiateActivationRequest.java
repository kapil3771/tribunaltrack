package com.tribunaltrack.caseregistry.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Staff request to issue a single-use activation code for a pre-registered stakeholder. */
public record InitiateActivationRequest(
        @NotNull Long personId,
        @NotBlank String username) {
}
