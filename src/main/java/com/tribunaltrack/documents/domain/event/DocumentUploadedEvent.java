package com.tribunaltrack.documents.domain.event;

import com.tribunaltrack.documents.domain.vo.DocumentCategory;
import com.tribunaltrack.shared.event.DomainEvent;

public final class DocumentUploadedEvent extends DomainEvent {
    private final Long documentId;
    private final Long caseId;
    private final DocumentCategory category;
    private final int versionNumber;

    public DocumentUploadedEvent(Long documentId, Long caseId, DocumentCategory category, int versionNumber) {
        this.documentId = documentId; this.caseId = caseId; this.category = category; this.versionNumber = versionNumber;
    }
    public Long documentId() { return documentId; }
    public Long caseId() { return caseId; }
    public DocumentCategory category() { return category; }
    public int versionNumber() { return versionNumber; }
}
