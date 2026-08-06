package com.tribunaltrack.workflow.app;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository; import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.exception.WorkflowGateException; import com.tribunaltrack.workflow.domain.repository.ComplianceLogRepository; import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import com.tribunaltrack.workflow.api.SubmissionGateApi; import com.tribunaltrack.workflow.api.AwardGateApi; import java.util.Set; import org.springframework.stereotype.Service;
@Service public class SubmissionGateService implements SubmissionGateApi, AwardGateApi {
 private final FormSubmissionRepository forms; private final ComplianceLogRepository logs;
 public SubmissionGateService(FormSubmissionRepository forms,ComplianceLogRepository logs){this.forms=forms;this.logs=logs;}
 public void validateFormSubmission(Long caseId, FormNumber number){
  if(number!=FormNumber.I) requireForms(caseId,Set.of(FormNumber.I),"Form I must precede downstream statutory forms");
  if(number==FormNumber.V) requireForms(caseId,Set.of(FormNumber.III,FormNumber.IV),"Form V requires Forms III and IV");
  if(number==FormNumber.VII){requireForms(caseId,Set.of(FormNumber.V,FormNumber.VIII,FormNumber.IX,FormNumber.X),"Form VII requires Forms V, VIII, IX and X"); requireMilestone(caseId,MilestoneType.SECTION_173_REPORT,"Form VII requires the section 173 report");}
 }
 public void validate(Long caseId,FormNumber number){validateFormSubmission(caseId,number);}
 public void validateAward(Long caseId){ requireForms(caseId,Set.of(FormNumber.VII,FormNumber.XI),"Award requires DAR filing and Form XI decision"); requireMilestone(caseId,MilestoneType.CLAIMANT_RESPONSE,"Award requires claimant response"); }
 private void requireForms(Long id,Set<FormNumber> required,String message){if(required.stream().anyMatch(f->!forms.existsByCaseIdAndFormNumber(id,f)))throw new WorkflowGateException(message);}
 private void requireMilestone(Long id,MilestoneType m,String message){if(logs.findByCaseId(id).stream().noneMatch(l->l.milestone()==m))throw new WorkflowGateException(message);}
}
