package com.tribunaltrack.caseregistry.api.dto;

import jakarta.validation.constraints.NotBlank;

/** Insurance policy update payload (Blueprint §5). */
public record UpdateInsurancePolicyRequest(
        Long vehicleId,
        @NotBlank(message = "policyNumber is required") String policyNumber,
        String period,
        String insurerName,
        String insurerAddress) {
}
