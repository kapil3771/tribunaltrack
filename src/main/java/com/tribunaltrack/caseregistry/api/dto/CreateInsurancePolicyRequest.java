package com.tribunaltrack.caseregistry.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Insurance policy registration payload (Blueprint §5; Form I item 8). Policy
 * number is mandatory; vehicle binding is optional at creation.
 */
public record CreateInsurancePolicyRequest(
        Long vehicleId,
        @NotBlank(message = "policyNumber is required") String policyNumber,
        String period,
        String insurerName,
        String insurerAddress) {
}
