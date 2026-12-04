package com.tribunaltrack.documents.infra.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface DocumentDescriptorJpaRepository extends JpaRepository<DocumentDescriptorJpaEntity,Long>{
 List<DocumentDescriptorJpaEntity> findByCaseIdOrderByCreatedAtDomainDesc(Long caseId);
 boolean existsByCaseIdAndCategoryAndStatus(Long caseId,String category,String status);
}
interface DocumentVersionJpaRepository extends JpaRepository<DocumentVersionJpaEntity,Long>{
 List<DocumentVersionJpaEntity> findByDocumentIdOrderByVersionNumberDesc(Long documentId);
 java.util.Optional<DocumentVersionJpaEntity> findByDocumentIdAndVersionNumber(Long documentId,int versionNumber);
}
