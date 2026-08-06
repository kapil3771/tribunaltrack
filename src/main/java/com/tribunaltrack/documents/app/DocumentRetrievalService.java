package com.tribunaltrack.documents.app;

import com.tribunaltrack.documents.app.port.ObjectStorage;
import com.tribunaltrack.documents.domain.model.DocumentDescriptor;
import com.tribunaltrack.documents.domain.model.DocumentVersion;
import com.tribunaltrack.documents.domain.repository.DocumentDescriptorRepository;
import com.tribunaltrack.documents.domain.repository.DocumentVersionRepository;
import com.tribunaltrack.documents.domain.vo.DocumentStatus;
import com.tribunaltrack.shared.exception.IntegrityException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DocumentRetrievalService {
    public record Download(DocumentVersion version, byte[] content) { }
    private final DocumentDescriptorRepository documents; private final DocumentVersionRepository versions;
    private final ObjectStorage storage; private final IntegrityService integrity;
    public DocumentRetrievalService(DocumentDescriptorRepository documents, DocumentVersionRepository versions,
            ObjectStorage storage, IntegrityService integrity) {
        this.documents=documents; this.versions=versions; this.storage=storage; this.integrity=integrity;
    }
    @Transactional(readOnly=true) public DocumentDescriptor get(Long id) { return documents.findById(id).orElseThrow(()->ResourceNotFoundException.of("Document",id)); }
    @Transactional(readOnly=true) public List<DocumentDescriptor> list(Long caseId) { return documents.findByCaseId(caseId); }
    @Transactional(readOnly=true) public List<DocumentVersion> versions(Long id) { get(id); return versions.findByDocumentId(id); }
    @Transactional(readOnly=true) public Download download(Long id,int number) {
        DocumentDescriptor descriptor=get(id); if(descriptor.status()==DocumentStatus.ARCHIVED) throw ResourceNotFoundException.of("Document",id);
        DocumentVersion version=versions.findByDocumentIdAndVersionNumber(id,number).orElseThrow(()->new ResourceNotFoundException("Document version not found"));
        byte[] content; try{content=storage.get(version.storageKey());}catch(RuntimeException e){throw IntegrityException.upstreamFailure("Document retrieval failed",e);}
        integrity.verify(content,version.contentHash()); return new Download(version,content);
    }
}
