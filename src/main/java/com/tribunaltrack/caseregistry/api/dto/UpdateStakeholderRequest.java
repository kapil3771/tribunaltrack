package com.tribunaltrack.caseregistry.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Person-details update payload (Blueprint §5 Stakeholders PUT). Updates the
 * mutable identity/contact fields of a person; the role links are managed
 * separately.
 */
public record UpdateStakeholderRequest(
        @NotBlank(message = "name is required") String name,
        String address,
        String mobile,
        String email,
        String aadhaar,
        String pan) {
}
