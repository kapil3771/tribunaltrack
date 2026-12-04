package com.tribunaltrack.workflow.domain.event;
import com.tribunaltrack.shared.event.DomainEvent; import com.tribunaltrack.workflow.domain.vo.MilestoneType; import java.time.LocalDate;
public final class DeadlineApproachingEvent extends DomainEvent { private final Long caseId; private final MilestoneType milestone; private final LocalDate dueDate;
 public DeadlineApproachingEvent(Long caseId,MilestoneType milestone,LocalDate dueDate){this.caseId=caseId;this.milestone=milestone;this.dueDate=dueDate;}
 public Long caseId(){return caseId;} public MilestoneType milestone(){return milestone;} public LocalDate dueDate(){return dueDate;} }
