package com.tribunaltrack.workflow.app;
import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.shared.exception.ResourceNotFoundException; import com.tribunaltrack.shared.exception.ValidationException; import com.tribunaltrack.workflow.domain.model.ExtensionRequest; import com.tribunaltrack.workflow.domain.model.StatutoryDeadline; import com.tribunaltrack.workflow.domain.repository.ExtensionRequestRepository; import com.tribunaltrack.workflow.domain.repository.StatutoryDeadlineRepository;
import java.time.LocalDate; import java.util.List; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
@Service public class ExtensionService { private final ExtensionRequestRepository requests; private final StatutoryDeadlineRepository deadlines; private final CaseAccessService caseAccess;
 public ExtensionService(ExtensionRequestRepository requests,StatutoryDeadlineRepository deadlines,CaseAccessService caseAccess){this.requests=requests;this.deadlines=deadlines;this.caseAccess=caseAccess;}
 @Transactional public ExtensionRequest request(Long caseId,Long deadlineId,LocalDate revised,String justification,Long user){
  StatutoryDeadline d=deadline(deadlineId);
  if(!d.caseId().equals(caseId))throw new ValidationException("Deadline does not belong to case");
  caseAccess.requireCase(d.caseId());
  if(!revised.isAfter(d.dueDate()))throw new ValidationException("Requested date must be after current deadline");
  return requests.save(ExtensionRequest.request(caseId,deadlineId,d.milestone(),revised,justification,user));}
 @Transactional public ExtensionRequest decide(Long id,boolean approved,String reason,Long user){
  ExtensionRequest r=requests.findById(id).orElseThrow(()->ResourceNotFoundException.of("ExtensionRequest",id));
  caseAccess.requireCase(r.caseId());
  r.decide(approved,reason,user);
  if(approved){StatutoryDeadline d=deadline(r.deadlineId());d.extendTo(r.requestedDate());deadlines.save(d);}
  return requests.save(r);}
 @Transactional(readOnly=true) public List<ExtensionRequest> list(Long caseId){caseAccess.requireCase(caseId);return requests.findByCaseId(caseId);} private StatutoryDeadline deadline(Long id){return deadlines.findById(id).orElseThrow(()->ResourceNotFoundException.of("StatutoryDeadline",id));}
}
