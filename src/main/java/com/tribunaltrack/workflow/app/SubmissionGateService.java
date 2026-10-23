package com.tribunaltrack.workflow.app;
import com.tribunaltrack.caseregistry.domain.model.Case; import com.tribunaltrack.caseregistry.domain.repository.CaseRepository; import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository; import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.exception.WorkflowGateException; import com.tribunaltrack.workflow.domain.repository.ComplianceLogRepository; import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import com.tribunaltrack.workflow.api.SubmissionGateApi; import com.tribunaltrack.workflow.api.AwardGateApi; import java.util.Set; import org.springframework.stereotype.Service;
@Service public class SubmissionGateService implements SubmissionGateApi, AwardGateApi {
 private final FormSubmissionRepository forms; private final ComplianceLogRepository logs; private final CaseRepository cases;
 private final com.tribunaltrack.documents.domain.repository.CaseDocumentQueryPort documents;
 @org.springframework.beans.factory.annotation.Autowired
 public SubmissionGateService(FormSubmissionRepository forms,ComplianceLogRepository logs,CaseRepository cases,com.tribunaltrack.documents.domain.repository.CaseDocumentQueryPort documents){this.forms=forms;this.logs=logs;this.cases=cases;this.documents=documents;}
 public void validateFormSubmission(Long caseId, FormNumber number){
  if(number!=FormNumber.I) requireForms(caseId,Set.of(FormNumber.I),"Form I must precede downstream statutory forms");
  if(number==FormNumber.V) requireForms(caseId,Set.of(FormNumber.III,FormNumber.IV),"Form V requires Forms III and IV");
  if(number==FormNumber.VII){requireForms(caseId,Set.of(FormNumber.V,FormNumber.VIII,FormNumber.IX,FormNumber.X),"Form VII requires Forms V, VIII, IX and X"); requireMilestone(caseId,MilestoneType.SECTION_173_REPORT,"Form VII requires the section 173 report milestone");
   if(!documents.hasAvailableCategory(caseId,com.tribunaltrack.documents.domain.vo.DocumentCategory.SECTION_173_REPORT))throw new WorkflowGateException("Upload an available section 173 report document on this case before filing the DAR; a milestone alone is insufficient");}
  if(number==FormNumber.XI) requireFormXiSequence(caseId);
 }
 // Form XI drives DAR_FILED -> TRIBUNAL_REVIEW -> INSURER_DECISION (Blueprint §8). The insurer's
 // decision may only be filed once the Tribunal has completed its review of the DAR, i.e. the case
 // is already in the state from which an INSURER_DECISION transition is legal (TRIBUNAL_REVIEW).
 // A duplicate is left to the submission lock rather than re-validated here.
 private void requireFormXiSequence(Long caseId){
  if(forms.existsByCaseIdAndFormNumber(caseId,FormNumber.XI)) return;
  CaseStatus status=cases.findById(caseId).map(Case::status).orElse(null);
  if(!WorkflowTransitionService.isLegal(status,CaseStatus.INSURER_DECISION))
   throw new WorkflowGateException("Form XI requires the Tribunal to have completed its review of the DAR first (case must be in TRIBUNAL_REVIEW, currently "+(status==null?"UNKNOWN":status)+"); record the DAR review transition, then file Form XI");
 }
 public void validate(Long caseId,FormNumber number){validateFormSubmission(caseId,number);}
 public void validateAward(Long caseId){ requireForms(caseId,Set.of(FormNumber.VII,FormNumber.XI),"Award requires DAR filing and Form XI decision"); requireMilestone(caseId,MilestoneType.CLAIMANT_RESPONSE,"Award requires claimant response"); }
 private void requireForms(Long id,Set<FormNumber> required,String message){if(required.stream().anyMatch(f->!forms.existsByCaseIdAndFormNumber(id,f)))throw new WorkflowGateException(message);}
 private void requireMilestone(Long id,MilestoneType m,String message){if(logs.findByCaseId(id).stream().noneMatch(l->l.milestone()==m))throw new WorkflowGateException(message);}
}
