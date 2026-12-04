package com.tribunaltrack.documents.api.dto;

import com.tribunaltrack.documents.domain.model.DocumentDescriptor;
import java.time.Instant;

public record DocumentResponse(Long id,Long caseId,String category,String title,String status,int latestVersionNumber,Instant createdAt,String visibility,Long insurancePolicyId){
 public static DocumentResponse from(DocumentDescriptor d){return new DocumentResponse(d.id(),d.caseId(),d.category().name(),d.title(),d.status().name(),d.latestVersionNumber(),d.createdAt(),d.visibility().name(),d.insurancePolicyId());}
}
