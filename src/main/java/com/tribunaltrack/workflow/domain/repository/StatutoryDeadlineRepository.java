package com.tribunaltrack.workflow.domain.repository;
import com.tribunaltrack.workflow.domain.model.StatutoryDeadline;
import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import java.time.LocalDate; import java.util.List; import java.util.Optional;
public interface StatutoryDeadlineRepository {
 StatutoryDeadline save(StatutoryDeadline deadline); List<StatutoryDeadline> saveAll(List<StatutoryDeadline> deadlines);
 List<StatutoryDeadline> findByCaseId(Long caseId); Optional<StatutoryDeadline> findById(Long id);
 Optional<StatutoryDeadline> findByCaseIdAndMilestone(Long caseId, MilestoneType milestone);
 List<StatutoryDeadline> findIncompleteDueOnOrBefore(LocalDate date);
}
