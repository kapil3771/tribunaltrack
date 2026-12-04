package com.tribunaltrack.desktop.api.workflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;

/**
 * Statutory deadline returned by {@code GET /api/v1/cases/{caseId}/deadlines}. Field names
 * mirror the backend {@code workflow.api.dto.DeadlineResponse} record exactly. {@code urgency}
 * is populated only for deadlines that are not yet met (backend computes it from the due date).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DeadlineRecord(
        Long id,
        String milestone,
        String basis,
        String legalReference,
        LocalDate originalDueDate,
        LocalDate dueDate,
        LocalDate actualDate,
        String delayStatus,
        String urgency) {
}
