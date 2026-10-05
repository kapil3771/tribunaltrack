package com.tribunaltrack.documents.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.documents.domain.model.DocumentDescriptor;
import com.tribunaltrack.documents.domain.repository.DocumentDescriptorRepository;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service public class DocumentVersionService {
 private final DocumentDescriptorRepository documents; private final CaseAccessService caseAccess;
 public DocumentVersionService(DocumentDescriptorRepository documents, CaseAccessService caseAccess){this.documents=documents;this.caseAccess=caseAccess;}
 @Transactional public DocumentDescriptor archive(Long id){var d=documents.findById(id).orElseThrow(()->ResourceNotFoundException.of("Document",id));caseAccess.requireCase(d.caseId());return documents.save(d.archive());}
}
