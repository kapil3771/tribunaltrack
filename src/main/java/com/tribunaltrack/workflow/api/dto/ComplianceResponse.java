package com.tribunaltrack.workflow.api.dto;
import com.tribunaltrack.workflow.domain.model.ComplianceLog; import java.time.Instant;
public record ComplianceResponse(Long id,String milestone,String detail,String delayStatus,Instant recordedAt){public static ComplianceResponse from(ComplianceLog l){return new ComplianceResponse(l.id(),l.milestone().name(),l.detail(),l.delayStatus().name(),l.recordedAt());}}
