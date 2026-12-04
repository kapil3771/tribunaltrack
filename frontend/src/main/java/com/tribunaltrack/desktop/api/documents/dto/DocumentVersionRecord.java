package com.tribunaltrack.desktop.api.documents.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Document version returned by {@code GET /api/v1/documents/{id}/versions} and by the upload
 * endpoints. Field names mirror the backend {@code documents.api.dto.DocumentVersionResponse}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DocumentVersionRecord(
        Long id,
        Long documentId,
        int versionNumber,
        String originalFilename,
        String mimeType,
        long sizeBytes,
        String sha256Hash,
        Long uploadedBy,
        Instant uploadedAt) {
}
