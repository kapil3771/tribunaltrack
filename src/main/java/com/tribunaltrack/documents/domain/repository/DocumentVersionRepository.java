package com.tribunaltrack.documents.domain.repository;

import com.tribunaltrack.documents.domain.model.DocumentVersion;
import java.util.List;
import java.util.Optional;

public interface DocumentVersionRepository {
    DocumentVersion save(DocumentVersion version);
    Optional<DocumentVersion> findByDocumentIdAndVersionNumber(Long documentId, int versionNumber);
    List<DocumentVersion> findByDocumentId(Long documentId);
}
