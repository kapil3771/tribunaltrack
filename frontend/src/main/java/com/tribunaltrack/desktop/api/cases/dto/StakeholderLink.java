package com.tribunaltrack.desktop.api.cases.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Stakeholder-role link returned by {@code GET /api/v1/cases/{caseId}/stakeholders}.
 * Mirrors the backend {@code caseregistry.api.dto.StakeholderResponse}: a person (by id)
 * holding a role on the case.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record StakeholderLink(
        Long caseId,
        Long personId,
        String role) {
}
