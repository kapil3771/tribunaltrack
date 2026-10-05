package com.tribunaltrack.documents.domain.event;

import com.tribunaltrack.documents.domain.vo.DocumentVisibility;
import com.tribunaltrack.shared.event.DomainEvent;

/**
 * Published when authorised case staff reclassify a document's visibility
 * (Patch E3). Carries the actor and the resulting scope so the audit trail
 * records who changed access and to what.
 */
public final class DocumentVisibilityChangedEvent extends DomainEvent {
    private final Long documentId;
    private final Long caseId;
    private final DocumentVisibility visibility;
    private final Long insurancePolicyId;
    private final Long actorUserId;

    public DocumentVisibilityChangedEvent(Long documentId, Long caseId, DocumentVisibility visibility,
            Long insurancePolicyId, Long actorUserId) {
        this.documentId = documentId;
        this.caseId = caseId;
        this.visibility = visibility;
        this.insurancePolicyId = insurancePolicyId;
        this.actorUserId = actorUserId;
    }

    public Long documentId() { return documentId; }
    public Long caseId() { return caseId; }
    public DocumentVisibility visibility() { return visibility; }
    public Long insurancePolicyId() { return insurancePolicyId; }
    public Long actorUserId() { return actorUserId; }
}
