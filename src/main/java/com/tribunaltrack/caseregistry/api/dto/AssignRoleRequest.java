package com.tribunaltrack.caseregistry.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Adds an additional role link to an existing person on their case (Blueprint §5
 * Stakeholders POST role variant).
 */
public record AssignRoleRequest(@NotBlank(message = "role is required") String role) {
}
