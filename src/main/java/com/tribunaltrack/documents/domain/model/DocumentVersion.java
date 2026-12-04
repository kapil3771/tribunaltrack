package com.tribunaltrack.documents.domain.model;

import com.tribunaltrack.documents.domain.vo.ContentHash;
import com.tribunaltrack.documents.domain.vo.StorageKey;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;

public record DocumentVersion(Long id, Long documentId, int versionNumber, String originalFilename,
        String mimeType, long sizeBytes, StorageKey storageKey, ContentHash contentHash,
        Long uploadedBy, Instant uploadedAt) {
    public DocumentVersion {
        if (versionNumber < 1) throw new ValidationException("Document version must be positive");
        if (originalFilename == null || originalFilename.isBlank() || originalFilename.length() > 255)
            throw new ValidationException("Original filename is required and must not exceed 255 characters");
        if (mimeType == null || mimeType.isBlank()) throw new ValidationException("Detected MIME type is required");
        if (sizeBytes < 1) throw new ValidationException("Document content must not be empty");
        if (uploadedBy == null || uploadedAt == null) throw new ValidationException("Document uploader and timestamp are required");
    }
}
