package com.tribunaltrack.workflow.app;
import com.tribunaltrack.workflow.domain.model.StatutoryDeadline; import com.tribunaltrack.workflow.domain.vo.DeadlineBasis; import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import java.time.LocalDate; import java.util.List; import org.springframework.stereotype.Service;
@Service public class DeadlineCalculationService {
 public List<StatutoryDeadline> registrationDeadlines(Long caseId, LocalDate accident) { return List.of(
  absolute(caseId,MilestoneType.FAR,accident.plusDays(2),"Para 2"), absolute(caseId,MilestoneType.RIGHTS_DELIVERED,accident.plusDays(10),"Para 3"),
  absolute(caseId,MilestoneType.DRIVER_FORM,accident.plusDays(30),"Para 4"), absolute(caseId,MilestoneType.OWNER_FORM,accident.plusDays(30),"Para 5"),
  absolute(caseId,MilestoneType.IAR,accident.plusDays(50),"Para 6"), absolute(caseId,MilestoneType.VICTIM_FORM,accident.plusDays(60),"Para 8"),
  absolute(caseId,MilestoneType.MINOR_CHILD_FORM,accident.plusDays(60),"Para 9"), absolute(caseId,MilestoneType.SECTION_173_REPORT,accident.plusDays(60),"Para 11"),
  absolute(caseId,MilestoneType.DAR,accident.plusDays(90),"Para 12"), absolute(caseId,MilestoneType.CONSENT_AWARD,accident.plusMonths(6),"Para 27"),
  absolute(caseId,MilestoneType.INQUIRY_AWARD,accident.plusMonths(9),"Para 29"), absolute(caseId,MilestoneType.LIABILITY_AWARD,accident.plusYears(1),"Para 30")); }
 public StatutoryDeadline offset(Long caseId, MilestoneType milestone, LocalDate trigger, int days, String ref) {
  return StatutoryDeadline.create(caseId,milestone,DeadlineBasis.TRIGGER_EVENT,ref,trigger.plusDays(days)); }
 private StatutoryDeadline absolute(Long id,MilestoneType m,LocalDate due,String ref){return StatutoryDeadline.create(id,m,DeadlineBasis.ACCIDENT_DATE,ref,due);}
}
