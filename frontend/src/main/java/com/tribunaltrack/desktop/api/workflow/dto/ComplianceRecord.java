package com.tribunaltrack.desktop.api.workflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Compliance-history entry returned by {@code GET /api/v1/cases/{caseId}/workflow/compliance}.
 * Field names mirror the backend {@code workflow.api.dto.ComplianceResponse} record exactly.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ComplianceRecord(
        Long id,
        String milestone,
        String detail,
        String delayStatus,
        Instant recordedAt) {
}
