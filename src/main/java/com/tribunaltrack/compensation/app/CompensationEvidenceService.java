package com.tribunaltrack.compensation.app;

import com.tribunaltrack.documents.app.DocumentRetrievalService;
import com.tribunaltrack.documents.domain.model.DocumentVersion;
import com.tribunaltrack.documents.domain.repository.DocumentVersionRepository;
import com.tribunaltrack.documents.domain.vo.DocumentStatus;
import com.tribunaltrack.procedural.domain.repository.ReasonedOrderRepository;
import com.tribunaltrack.procedural.domain.vo.OrderStatus;
import com.tribunaltrack.procedural.domain.vo.OrderType;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;
import org.springframework.stereotype.Service;

/** Pins existing uploaded versions. A link proves provenance, not truth or external verification. */
@Service
public class CompensationEvidenceService {
    private final DocumentRetrievalService documents;
    private final DocumentVersionRepository versions;
    private final ReasonedOrderRepository orders;
    private final CompensationAuthorization authorization;
    public CompensationEvidenceService(DocumentRetrievalService documents, DocumentVersionRepository versions,
            ReasonedOrderRepository orders, CompensationAuthorization authorization) {
        this.documents = documents; this.versions = versions; this.orders=orders; this.authorization=authorization;
    }
    public DocumentVersion require(Long caseId, Long documentId, Integer versionNumber, String expectedHash,
            boolean requireOrder) {
        authorization.require("DOCUMENT_READ");
        if (requireOrder) authorization.require("ORDER_READ");
        if (documentId == null || versionNumber == null || versionNumber < 1)
            throw new ValidationException("Select an uploaded evidence document and version");
        var document = documents.get(documentId);
        if (!caseId.equals(document.caseId()) || document.status() != DocumentStatus.AVAILABLE)
            throw new ValidationException("Evidence must be available on this case");
        if (requireOrder && orders.findByCaseId(caseId).stream().noneMatch(o -> o.orderType()==OrderType.AWARD
                && o.status()==OrderStatus.CERTIFIED_COPY_ISSUED && documentId.equals(o.certifiedCopyDocumentId())))
            throw new ValidationException("Select the uploaded certified copy of a recorded operative AWARD order");
        var version = versions.findByDocumentIdAndVersionNumber(documentId, versionNumber)
                .orElseThrow(() -> new ValidationException("Evidence version has not been uploaded"));
        if (expectedHash != null && !Objects.equals(expectedHash, version.contentHash().value()))
            throw new ValidationException("The saved evidence fingerprint no longer matches");
        return version;
    }
}
