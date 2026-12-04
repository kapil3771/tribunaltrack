package com.tribunaltrack.documents.domain.repository;

import com.tribunaltrack.documents.domain.vo.DocumentCategory;

public interface CaseDocumentQueryPort {
    boolean hasAvailableCategory(Long caseId, DocumentCategory category);
}
