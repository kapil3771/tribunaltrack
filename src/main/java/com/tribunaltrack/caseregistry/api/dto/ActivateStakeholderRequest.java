package com.tribunaltrack.caseregistry.api.dto;

import jakarta.validation.constraints.NotBlank;

/** Public request to exchange an activation code for credentials. */
public record ActivateStakeholderRequest(
        @NotBlank String code,
        @NotBlank String password) {
}
