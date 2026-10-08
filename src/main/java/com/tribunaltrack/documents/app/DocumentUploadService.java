package com.tribunaltrack.documents.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.documents.app.port.ContentInspector;
import com.tribunaltrack.documents.app.port.MalwareScanOutcome;
import com.tribunaltrack.documents.app.port.MalwareScanResult;
import com.tribunaltrack.documents.app.port.MalwareScanner;
import com.tribunaltrack.documents.app.port.ObjectStorage;
import com.tribunaltrack.documents.domain.event.DocumentUploadedEvent;
import com.tribunaltrack.documents.domain.model.DocumentDescriptor;
import com.tribunaltrack.documents.domain.model.DocumentVersion;
import com.tribunaltrack.documents.domain.repository.DocumentDescriptorRepository;
import com.tribunaltrack.documents.domain.repository.DocumentVersionRepository;
import com.tribunaltrack.documents.domain.vo.DocumentCategory;
import com.tribunaltrack.documents.domain.vo.StorageKey;
import com.tribunaltrack.shared.exception.IntegrityException;
import com.tribunaltrack.shared.observability.BusinessMetrics;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DocumentUploadService {
    static final long MAX_SIZE_BYTES = 50L * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of("application/pdf", "image/jpeg", "image/png", "video/mp4");
    private final CaseAccessService caseAccess;
    private final DocumentDescriptorRepository documents;
    private final DocumentVersionRepository versions;
    private final ObjectStorage storage;
    private final MalwareScanner scanner;
    private final ContentInspector inspector;
    private final IntegrityService integrity;
    private final ApplicationEventPublisher events;

    public DocumentUploadService(CaseAccessService caseAccess, DocumentDescriptorRepository documents,
            DocumentVersionRepository versions, ObjectStorage storage, MalwareScanner scanner,
            ContentInspector inspector, IntegrityService integrity, ApplicationEventPublisher events) {
        this.caseAccess = caseAccess; this.documents = documents; this.versions = versions; this.storage = storage;
        this.scanner = scanner; this.inspector = inspector; this.integrity = integrity; this.events = events;
    }

    @Transactional
    public DocumentVersion upload(Long caseId, DocumentCategory category, String title,
            String originalFilename, String declaredMimeType, byte[] content, Long uploadedBy) {
        caseAccess.requireCase(caseId);
        DocumentDescriptor descriptor = documents.save(DocumentDescriptor.create(caseId, category, title, uploadedBy, Instant.now()));
        return storeVersion(descriptor, originalFilename, declaredMimeType, content, uploadedBy);
    }

    @Transactional
    public DocumentVersion uploadVersion(Long documentId, String originalFilename,
            String declaredMimeType, byte[] content, Long uploadedBy) {
        DocumentDescriptor descriptor = documents.findById(documentId)
                .orElseThrow(() -> ResourceNotFoundException.of("Document", documentId));
        caseAccess.requireCase(descriptor.caseId());
        return storeVersion(descriptor, originalFilename, declaredMimeType, content, uploadedBy);
    }

    private DocumentVersion storeVersion(DocumentDescriptor descriptor, String filename,
            String declaredMimeType, byte[] content, Long uploadedBy) {
        validateContent(content);
        String detected = inspector.detectMimeType(content);
        if (!ALLOWED_TYPES.contains(detected)) throw new ValidationException("Unsupported document MIME type: " + detected);
        if (declaredMimeType != null && !declaredMimeType.isBlank() && !detected.equalsIgnoreCase(declaredMimeType))
            throw new ValidationException("Declared MIME type does not match document content");
        MalwareScanResult scan = scanner.scan(content);
        if (scan.outcome() == MalwareScanOutcome.INFECTED) {
            BusinessMetrics.documentScanRejected();
            throw new IntegrityException("Document failed malware scanning: " + scan.signature());
        }
        if (scan.outcome() == MalwareScanOutcome.UNAVAILABLE) {
            BusinessMetrics.documentScanUnavailable();
            throw IntegrityException.upstreamFailure("Malware scanning is unavailable",
                    new IllegalStateException(scan.detail()));
        }
        BusinessMetrics.documentScanClean();
        int number = descriptor.latestVersionNumber() + 1;
        StorageKey key = new StorageKey("cases/" + descriptor.caseId() + "/documents/" + descriptor.id()
                + "/versions/" + number + "/" + UUID.randomUUID());
        try { storage.put(key, content); }
        catch (RuntimeException exception) { throw IntegrityException.upstreamFailure("Document storage failed", exception); }
        DocumentVersion version = versions.save(new DocumentVersion(null, descriptor.id(), number, filename,
                detected, content.length, key, integrity.hash(content), uploadedBy, Instant.now()));
        documents.save(descriptor.advanceTo(number));
        events.publishEvent(new DocumentUploadedEvent(descriptor.id(), descriptor.caseId(), descriptor.category(), number));
        return version;
    }

    private void validateContent(byte[] content) {
        if (content == null || content.length == 0) throw new ValidationException("Document content is required");
        if (content.length > MAX_SIZE_BYTES) throw new ValidationException("Document exceeds the 50 MB size limit");
    }
}
