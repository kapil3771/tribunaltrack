package com.tribunaltrack.documents.domain.model;

import com.tribunaltrack.documents.domain.vo.DocumentCategory;
import com.tribunaltrack.documents.domain.vo.DocumentStatus;
import com.tribunaltrack.shared.exception.DomainException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;

public record DocumentDescriptor(Long id, Long caseId, DocumentCategory category, String title,
        Long uploadedBy, DocumentStatus status, int latestVersionNumber, Instant createdAt) {
    public DocumentDescriptor {
        if (caseId == null || uploadedBy == null) throw new ValidationException("Case and uploader are required");
        if (title == null || title.isBlank() || title.length() > 200)
            throw new ValidationException("Document title is required and must not exceed 200 characters");
        if (latestVersionNumber < 0) throw new ValidationException("Latest version cannot be negative");
    }

    public static DocumentDescriptor create(Long caseId, DocumentCategory category, String title,
            Long uploadedBy, Instant now) {
        return new DocumentDescriptor(null, caseId, category, title.trim(), uploadedBy,
                DocumentStatus.AVAILABLE, 0, now);
    }

    public DocumentDescriptor advanceTo(int version) {
        if (status == DocumentStatus.ARCHIVED) throw new DomainException("Archived documents cannot receive new versions");
        if (version != latestVersionNumber + 1) throw new DomainException("Document versions must be sequential");
        return new DocumentDescriptor(id, caseId, category, title, uploadedBy, status, version, createdAt);
    }

    public DocumentDescriptor archive() {
        return new DocumentDescriptor(id, caseId, category, title, uploadedBy,
                DocumentStatus.ARCHIVED, latestVersionNumber, createdAt);
    }
}
