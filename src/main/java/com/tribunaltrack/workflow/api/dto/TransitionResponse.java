package com.tribunaltrack.workflow.api.dto;
import com.tribunaltrack.caseregistry.domain.model.Case;
public record TransitionResponse(Long caseId,String status){public static TransitionResponse from(Case c){return new TransitionResponse(c.id(),c.status().name());}}
