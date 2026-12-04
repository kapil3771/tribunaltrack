package com.tribunaltrack.workflow.app;
import com.tribunaltrack.caseregistry.app.CaseAccessService; import com.tribunaltrack.caseregistry.domain.model.Case; import com.tribunaltrack.caseregistry.domain.repository.CaseRepository; import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.shared.exception.ResourceNotFoundException; import com.tribunaltrack.shared.exception.WorkflowGateException;
import com.tribunaltrack.workflow.domain.event.CaseStatusChangedEvent; import com.tribunaltrack.workflow.domain.model.ComplianceLog; import com.tribunaltrack.workflow.domain.repository.ComplianceLogRepository; import com.tribunaltrack.workflow.domain.vo.DelayStatus; import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import java.util.EnumMap; import java.util.Map; import java.util.Set; import org.springframework.context.ApplicationEventPublisher; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
@Service public class WorkflowTransitionService {
 private static final Map<CaseStatus,Set<CaseStatus>> LEGAL=new EnumMap<>(CaseStatus.class);
 // NOTE: there is no generic transition into CLOSED. Closure is a reasoned,
 // evidenced operation owned by CaseClosureService (Decision D); a plain
 // COMPLIANCE_VERIFIED -> CLOSED transition is deliberately not legal here.
 static { LEGAL.put(CaseStatus.DRAFT,Set.of(CaseStatus.REGISTERED)); LEGAL.put(CaseStatus.REGISTERED,Set.of(CaseStatus.FAR_FILED)); LEGAL.put(CaseStatus.FAR_FILED,Set.of(CaseStatus.RIGHTS_DELIVERED)); LEGAL.put(CaseStatus.RIGHTS_DELIVERED,Set.of(CaseStatus.FORMS_COLLECTED)); LEGAL.put(CaseStatus.FORMS_COLLECTED,Set.of(CaseStatus.IAR_FILED)); LEGAL.put(CaseStatus.IAR_FILED,Set.of(CaseStatus.VICTIM_FORMS_COLLECTED)); LEGAL.put(CaseStatus.VICTIM_FORMS_COLLECTED,Set.of(CaseStatus.DAR_FILED)); LEGAL.put(CaseStatus.DAR_FILED,Set.of(CaseStatus.TRIBUNAL_REVIEW)); LEGAL.put(CaseStatus.TRIBUNAL_REVIEW,Set.of(CaseStatus.INSURER_DECISION)); LEGAL.put(CaseStatus.INSURER_DECISION,Set.of(CaseStatus.CONSENT_AWARD,CaseStatus.INQUIRY)); LEGAL.put(CaseStatus.CONSENT_AWARD,Set.of(CaseStatus.AWARDED)); LEGAL.put(CaseStatus.INQUIRY,Set.of(CaseStatus.AWARDED)); LEGAL.put(CaseStatus.AWARDED,Set.of(CaseStatus.DISBURSEMENT_PENDING)); LEGAL.put(CaseStatus.DISBURSEMENT_PENDING,Set.of(CaseStatus.COMPLIANCE_VERIFIED)); }
 private final CaseRepository cases; private final SubmissionGateService gates; private final ComplianceLogRepository logs; private final ApplicationEventPublisher events; private final CaseAccessService caseAccess;
 public WorkflowTransitionService(CaseRepository cases,SubmissionGateService gates,ComplianceLogRepository logs,ApplicationEventPublisher events,CaseAccessService caseAccess){this.cases=cases;this.gates=gates;this.logs=logs;this.events=events;this.caseAccess=caseAccess;}
 @Transactional public Case transition(Long caseId,CaseStatus target,String reason){return apply(caseAccess.requireCase(caseId),target,reason);}
 /**
  * Automatic transition that is the statutory consequence of an operation already
  * authorized at its own boundary (e.g. Form XI advances DAR_FILED -> INSURER_DECISION).
  * Runs without a caller record-scope check so the consequence is not falsely denied to
  * the assigned participant who legitimately submitted the form; the transition
  * legality and gates are still enforced. Not exposed via any controller.
  */
 @Transactional public Case transitionAsSystem(Long caseId,CaseStatus target,String reason){return apply(cases.findById(caseId).orElseThrow(()->ResourceNotFoundException.of("Case",caseId)),target,reason);}
 private Case apply(Case entity,CaseStatus target,String reason){CaseStatus source=entity.status();
  if(!LEGAL.getOrDefault(source,Set.of()).contains(target))throw new WorkflowGateException("Illegal case transition from "+source+" to "+target);
  if(target==CaseStatus.AWARDED)gates.validateAward(entity.id()); entity.changeStatus(target); Case saved=cases.save(entity);
  logs.save(ComplianceLog.record(entity.id(),MilestoneType.TRANSITION,source+" -> "+target+(reason==null?"":" | "+reason),DelayStatus.ON_TIME)); events.publishEvent(new CaseStatusChangedEvent(entity.id(),source,target)); return saved; }
 public static boolean isLegal(CaseStatus source,CaseStatus target){return LEGAL.getOrDefault(source,Set.of()).contains(target);}
}
