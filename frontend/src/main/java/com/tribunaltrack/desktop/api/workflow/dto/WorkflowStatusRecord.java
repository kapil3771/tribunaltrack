package com.tribunaltrack.desktop.api.workflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Case workflow snapshot returned by {@code GET /api/v1/cases/{caseId}/workflow}. Field names
 * mirror the backend {@code workflow.api.dto.TransitionResponse} record exactly.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WorkflowStatusRecord(
        Long caseId,
        String status) {
}
