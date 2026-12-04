package com.tribunaltrack.documents.api.dto;

import com.tribunaltrack.documents.domain.model.DocumentVersion;
import java.time.Instant;

public record DocumentVersionResponse(Long id,Long documentId,int versionNumber,String originalFilename,String mimeType,long sizeBytes,String sha256Hash,Long uploadedBy,Instant uploadedAt){
 public static DocumentVersionResponse from(DocumentVersion v){return new DocumentVersionResponse(v.id(),v.documentId(),v.versionNumber(),v.originalFilename(),v.mimeType(),v.sizeBytes(),v.contentHash().value(),v.uploadedBy(),v.uploadedAt());}
}
