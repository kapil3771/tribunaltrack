package com.tribunaltrack.workflow.app;
import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.shared.exception.ResourceNotFoundException; import com.tribunaltrack.workflow.domain.model.ComplianceLog; import com.tribunaltrack.workflow.domain.model.StatutoryDeadline; import com.tribunaltrack.workflow.domain.repository.ComplianceLogRepository; import com.tribunaltrack.workflow.domain.repository.StatutoryDeadlineRepository; import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import java.time.LocalDate; import java.util.List; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
@Service public class DeadlineQueryService { private final StatutoryDeadlineRepository deadlines; private final ComplianceLogRepository logs; private final CaseAccessService caseAccess;
 public DeadlineQueryService(StatutoryDeadlineRepository deadlines,ComplianceLogRepository logs,CaseAccessService caseAccess){this.deadlines=deadlines;this.logs=logs;this.caseAccess=caseAccess;}
 @Transactional(readOnly=true) public List<StatutoryDeadline> list(Long caseId){caseAccess.requireCase(caseId);return deadlines.findByCaseId(caseId);} @Transactional(readOnly=true) public List<ComplianceLog> history(Long caseId){caseAccess.requireCase(caseId);return logs.findByCaseId(caseId);}
 @Transactional public void complete(Long caseId,MilestoneType milestone,LocalDate date){StatutoryDeadline d=deadlines.findByCaseIdAndMilestone(caseId,milestone).orElseThrow(()->ResourceNotFoundException.of("StatutoryDeadline",milestone)); d.complete(date); deadlines.save(d); logs.save(ComplianceLog.record(caseId,milestone,"Deadline completed on "+date,d.delayStatus()));}
}
