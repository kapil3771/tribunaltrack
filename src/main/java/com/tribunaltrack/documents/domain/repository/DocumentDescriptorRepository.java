package com.tribunaltrack.documents.domain.repository;

import com.tribunaltrack.documents.domain.model.DocumentDescriptor;
import com.tribunaltrack.documents.domain.vo.DocumentCategory;
import java.util.List;
import java.util.Optional;

public interface DocumentDescriptorRepository {
    DocumentDescriptor save(DocumentDescriptor document);
    Optional<DocumentDescriptor> findById(Long id);
    List<DocumentDescriptor> findByCaseId(Long caseId);
    boolean existsAvailableByCaseIdAndCategory(Long caseId, DocumentCategory category);
}
