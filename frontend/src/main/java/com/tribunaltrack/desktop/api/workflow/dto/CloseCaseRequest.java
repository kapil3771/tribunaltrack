package com.tribunaltrack.desktop.api.workflow.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Case-closure payload mirroring the frozen backend
 * {@code workflow.api.dto.CloseCaseRequest} ({@code POST /api/v1/cases/{caseId}/closure}).
 *
 * <p>{@code basis} and {@code evidenceReference} are required (the latter at most 500
 * characters); {@code reason} is optional and at most 1000 characters. Blank fields are omitted
 * from the JSON body, following the project convention.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CloseCaseRequest(String basis, String evidenceReference, String reason) {

    public CloseCaseRequest {
        basis = (basis == null || basis.isBlank()) ? null : basis.trim();
        evidenceReference = (evidenceReference == null || evidenceReference.isBlank())
                ? null : evidenceReference.trim();
        reason = (reason == null || reason.isBlank()) ? null : reason.trim();
    }
}
