package com.tribunaltrack.desktop.api.forms.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Form submission metadata returned by {@code GET /api/v1/cases/{caseId}/forms},
 * {@code GET /api/v1/forms/{submissionId}} and the submit endpoint. Field names mirror the
 * backend {@code forms.api.dto.FormResponse} record exactly.
 *
 * <p>The backend deliberately does not expose the submitted payload through the API, so the
 * desktop client can only present the metadata below (plus the rendered PDF when permitted).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record FormRecord(
        Long id,
        Long caseId,
        String formNumber,
        String status,
        Long submittedBy,
        Instant submittedAt,
        Instant lockedAt,
        Long insurancePolicyId) {
}
