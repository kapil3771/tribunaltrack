package com.tribunaltrack.documents.domain.model;

import com.tribunaltrack.documents.domain.vo.DocumentCategory;
import com.tribunaltrack.documents.domain.vo.DocumentStatus;
import com.tribunaltrack.documents.domain.vo.DocumentVisibility;
import com.tribunaltrack.shared.exception.DomainException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;

public record DocumentDescriptor(Long id, Long caseId, DocumentCategory category, String title,
        Long uploadedBy, DocumentStatus status, int latestVersionNumber, Instant createdAt,
        DocumentVisibility visibility, Long insurancePolicyId) {
    public DocumentDescriptor {
        if (caseId == null || uploadedBy == null) throw new ValidationException("Case and uploader are required");
        if (title == null || title.isBlank() || title.length() > 200)
            throw new ValidationException("Document title is required and must not exceed 200 characters");
        if (latestVersionNumber < 0) throw new ValidationException("Latest version cannot be negative");
        if (visibility == null) throw new ValidationException("Document visibility is required");
        if (visibility.isPolicyScoped() && insurancePolicyId == null)
            throw new ValidationException("Policy-scoped visibility requires an insurance policy");
        if (!visibility.isPolicyScoped() && insurancePolicyId != null)
            throw new ValidationException("Insurance policy is only valid for policy-scoped visibility");
    }

    /** Creates a new document restricted to the case owner and oversight by default. */
    public static DocumentDescriptor create(Long caseId, DocumentCategory category, String title,
            Long uploadedBy, Instant now) {
        return create(caseId, category, title, uploadedBy, now,
                DocumentVisibility.OWNER_OVERSIGHT_ONLY, null);
    }

    public static DocumentDescriptor create(Long caseId, DocumentCategory category, String title,
            Long uploadedBy, Instant now, DocumentVisibility visibility, Long insurancePolicyId) {
        return new DocumentDescriptor(null, caseId, category, title.trim(), uploadedBy,
                DocumentStatus.AVAILABLE, 0, now, visibility, insurancePolicyId);
    }

    public DocumentDescriptor advanceTo(int version) {
        if (status == DocumentStatus.ARCHIVED) throw new DomainException("Archived documents cannot receive new versions");
        if (version != latestVersionNumber + 1) throw new DomainException("Document versions must be sequential");
        return new DocumentDescriptor(id, caseId, category, title, uploadedBy, status, version, createdAt,
                visibility, insurancePolicyId);
    }

    public DocumentDescriptor archive() {
        return new DocumentDescriptor(id, caseId, category, title, uploadedBy,
                DocumentStatus.ARCHIVED, latestVersionNumber, createdAt, visibility, insurancePolicyId);
    }

    /**
     * Reclassifies the document's visibility. The service layer validates that a
     * policy-scoped document references a policy belonging to the same case.
     */
    public DocumentDescriptor withVisibility(DocumentVisibility newVisibility, Long policyId) {
        return new DocumentDescriptor(id, caseId, category, title, uploadedBy, status,
                latestVersionNumber, createdAt, newVisibility, policyId);
    }
}
