package com.tribunaltrack.desktop.api.workflow.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Extension-decision payload mirroring the frozen backend
 * {@code workflow.api.dto.DecideExtensionRequest}
 * ({@code PATCH /api/v1/cases/{caseId}/extensions/{id}}).
 *
 * <p>{@code approved} selects approval ({@code true}) or refusal ({@code false}) and
 * {@code decisionReason} is required by the domain (non-blank). A null/blank reason is omitted
 * from the JSON body; an explicit {@code approved} value is always sent.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DecideExtensionRequest(Boolean approved, String decisionReason) {

    public DecideExtensionRequest {
        decisionReason = (decisionReason == null || decisionReason.isBlank()) ? null : decisionReason.trim();
    }
}
