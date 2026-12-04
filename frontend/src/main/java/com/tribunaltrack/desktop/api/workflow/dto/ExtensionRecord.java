package com.tribunaltrack.desktop.api.workflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Extension request returned by {@code GET /api/v1/cases/{caseId}/extensions} and the
 * request/decision write endpoints. Field names mirror the backend
 * {@code workflow.api.dto.ExtensionResponse} record exactly. {@code status} is one of
 * {@code PENDING}, {@code APPROVED}, {@code REFUSED}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ExtensionRecord(
        Long id,
        Long caseId,
        Long deadlineId,
        String milestone,
        LocalDate requestedDate,
        String justification,
        Long requestedBy,
        Instant requestedAt,
        String status,
        String decisionReason,
        Long decidedBy,
        Instant decidedAt) {
}
