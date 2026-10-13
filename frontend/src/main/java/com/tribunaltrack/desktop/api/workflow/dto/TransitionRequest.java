package com.tribunaltrack.desktop.api.workflow.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Workflow-transition payload mirroring the frozen backend
 * {@code workflow.api.dto.TransitionRequest} ({@code POST /api/v1/cases/{caseId}/workflow/transitions}).
 *
 * <p>{@code targetStatus} is required by the backend (non-blank, a {@code CaseStatus} name).
 * {@code reason} is optional and omitted from the JSON body when null or blank.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TransitionRequest(String targetStatus, String reason) {

    public TransitionRequest {
        targetStatus = targetStatus == null ? null : targetStatus.trim();
        reason = (reason == null || reason.isBlank()) ? null : reason.trim();
    }
}
