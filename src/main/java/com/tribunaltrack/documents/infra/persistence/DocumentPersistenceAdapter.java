package com.tribunaltrack.documents.infra.persistence;

import com.tribunaltrack.documents.domain.model.DocumentDescriptor;
import com.tribunaltrack.documents.domain.model.DocumentVersion;
import com.tribunaltrack.documents.domain.repository.CaseDocumentQueryPort;
import com.tribunaltrack.documents.domain.repository.DocumentDescriptorRepository;
import com.tribunaltrack.documents.domain.repository.DocumentVersionRepository;
import com.tribunaltrack.documents.domain.vo.*;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class DocumentPersistenceAdapter implements DocumentDescriptorRepository,DocumentVersionRepository,CaseDocumentQueryPort {
 private final DocumentDescriptorJpaRepository documents; private final DocumentVersionJpaRepository versions;
 public DocumentPersistenceAdapter(DocumentDescriptorJpaRepository documents,DocumentVersionJpaRepository versions){this.documents=documents;this.versions=versions;}
 public DocumentDescriptor save(DocumentDescriptor d){var e=d.id()==null?new DocumentDescriptorJpaEntity():documents.findById(d.id()).orElseThrow();e.caseId=d.caseId();e.category=d.category().name();e.title=d.title();e.uploadedBy=d.uploadedBy();e.status=d.status().name();e.latestVersionNumber=d.latestVersionNumber();e.createdAtDomain=d.createdAt();e.visibility=d.visibility().name();e.insurancePolicyId=d.insurancePolicyId();return domain(documents.save(e));}
 public Optional<DocumentDescriptor> findById(Long id){return documents.findById(id).map(this::domain);}
 public List<DocumentDescriptor> findByCaseId(Long id){return documents.findByCaseIdOrderByCreatedAtDomainDesc(id).stream().map(this::domain).toList();}
 public boolean existsAvailableByCaseIdAndCategory(Long id,DocumentCategory category){return documents.existsByCaseIdAndCategoryAndStatus(id,category.name(),DocumentStatus.AVAILABLE.name());}
 public boolean hasAvailableCategory(Long id,DocumentCategory category){return documents.findByCaseIdOrderByCreatedAtDomainDesc(id).stream().anyMatch(d->category.name().equals(d.category)&&DocumentStatus.AVAILABLE.name().equals(d.status)&&d.latestVersionNumber>0&&versions.findByDocumentIdAndVersionNumber(d.getId(),d.latestVersionNumber).isPresent());}
 public DocumentVersion save(DocumentVersion v){var e=new DocumentVersionJpaEntity();e.documentId=v.documentId();e.versionNumber=v.versionNumber();e.originalFilename=v.originalFilename();e.mimeType=v.mimeType();e.sizeBytes=v.sizeBytes();e.objectKey=v.storageKey().value();e.hash=v.contentHash().value();e.uploadedBy=v.uploadedBy();e.uploadedAt=v.uploadedAt();return domain(versions.save(e));}
 public Optional<DocumentVersion> findByDocumentIdAndVersionNumber(Long id,int number){return versions.findByDocumentIdAndVersionNumber(id,number).map(this::domain);}
 public List<DocumentVersion> findByDocumentId(Long id){return versions.findByDocumentIdOrderByVersionNumberDesc(id).stream().map(this::domain).toList();}
 private DocumentDescriptor domain(DocumentDescriptorJpaEntity e){return new DocumentDescriptor(e.getId(),e.caseId,DocumentCategory.valueOf(e.category),e.title,e.uploadedBy,DocumentStatus.valueOf(e.status),e.latestVersionNumber,e.createdAtDomain,DocumentVisibility.valueOf(e.visibility),e.insurancePolicyId);}
 private DocumentVersion domain(DocumentVersionJpaEntity e){return new DocumentVersion(e.getId(),e.documentId,e.versionNumber,e.originalFilename,e.mimeType,e.sizeBytes,new StorageKey(e.objectKey),new ContentHash(e.hash),e.uploadedBy,e.uploadedAt);}
}
