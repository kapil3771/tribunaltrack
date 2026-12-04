package com.tribunaltrack.workflow.domain.event;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus; import com.tribunaltrack.shared.event.DomainEvent;
public final class CaseStatusChangedEvent extends DomainEvent {
 private final Long caseId; private final CaseStatus source; private final CaseStatus target;
 public CaseStatusChangedEvent(Long caseId, CaseStatus source, CaseStatus target){this.caseId=caseId;this.source=source;this.target=target;}
 public Long caseId(){return caseId;} public CaseStatus source(){return source;} public CaseStatus target(){return target;}
}
