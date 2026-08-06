package com.tribunaltrack.documents.app;

import com.tribunaltrack.documents.domain.model.DocumentDescriptor;
import com.tribunaltrack.documents.domain.repository.DocumentDescriptorRepository;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service public class DocumentVersionService {
 private final DocumentDescriptorRepository documents; public DocumentVersionService(DocumentDescriptorRepository documents){this.documents=documents;}
 @Transactional public DocumentDescriptor archive(Long id){var d=documents.findById(id).orElseThrow(()->ResourceNotFoundException.of("Document",id));return documents.save(d.archive());}
}
