package com.tribunaltrack.desktop.api.workflow.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Case-revival payload mirroring the frozen backend
 * {@code workflow.api.dto.ReviveCaseRequest} ({@code POST /api/v1/cases/{caseId}/revival}).
 *
 * <p>{@code orderReference} is required (non-blank, at most 500 characters). Revival restores the
 * case's exact pre-closure status; it is not a generic workflow transition.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ReviveCaseRequest(String orderReference) {

    public ReviveCaseRequest {
        orderReference = (orderReference == null || orderReference.isBlank()) ? null : orderReference.trim();
    }
}
