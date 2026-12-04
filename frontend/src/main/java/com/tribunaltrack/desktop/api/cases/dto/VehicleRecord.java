package com.tribunaltrack.desktop.api.cases.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Vehicle projection returned by {@code GET /api/v1/cases/{caseId}/vehicles}.
 * Mirrors the backend {@code caseregistry.api.dto.VehicleResponse}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record VehicleRecord(
        Long id,
        Long caseId,
        String registrationNumber,
        boolean offending,
        Long driverPersonId,
        Long ownerPersonId) {
}
