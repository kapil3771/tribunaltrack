package com.tribunaltrack.workflow.app;
import com.tribunaltrack.workflow.domain.model.ComplianceLog; import com.tribunaltrack.workflow.domain.repository.ComplianceLogRepository; import com.tribunaltrack.workflow.domain.vo.DelayStatus; import com.tribunaltrack.workflow.domain.vo.MilestoneType; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
@Service public class ComplianceService { private final ComplianceLogRepository logs; public ComplianceService(ComplianceLogRepository logs){this.logs=logs;}
 @Transactional public ComplianceLog record(Long caseId,MilestoneType milestone,String detail){return logs.save(ComplianceLog.record(caseId,milestone,detail,DelayStatus.ON_TIME));}}
