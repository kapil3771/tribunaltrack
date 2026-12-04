package com.tribunaltrack.desktop.api.forms.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Statutory form copy metadata returned by the copy endpoints. Field names mirror the backend
 * {@code forms.api.dto.FormCopyResponse} record exactly. {@code formNumber}, {@code caseReference}
 * and {@code submittedBy} are display enrichment for the recipient inbox and are null when the
 * backend cannot resolve them.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CopyRecord(
        Long id,
        Long formSubmissionId,
        Long caseId,
        String recipientKind,
        Long recipientUserId,
        String recipientLabel,
        String status,
        Instant deliveredAt,
        Instant acknowledgedAt,
        String lastError,
        String formNumber,
        String caseReference,
        Long submittedBy) {
}
