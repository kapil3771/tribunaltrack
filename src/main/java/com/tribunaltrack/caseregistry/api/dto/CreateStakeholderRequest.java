package com.tribunaltrack.caseregistry.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Stakeholder registration payload (Blueprint §5 Stakeholders POST). Records a
 * person under a case in a given {@code StakeholderRole}. Identity documents
 * (aadhaar/pan) are optional.
 */
public record CreateStakeholderRequest(
        @NotBlank(message = "role is required") String role,
        @NotBlank(message = "name is required") String name,
        String address,
        String mobile,
        String email,
        String aadhaar,
        String pan) {
}
