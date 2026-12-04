package com.tribunaltrack.desktop.api.documents.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Document descriptor returned by {@code GET /api/v1/cases/{caseId}/documents}.
 * Field names mirror the backend {@code documents.api.dto.DocumentResponse} record.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DocumentRecord(
        Long id,
        Long caseId,
        String category,
        String title,
        String status,
        int latestVersionNumber,
        Instant createdAt,
        String visibility,
        Long insurancePolicyId) {
}
