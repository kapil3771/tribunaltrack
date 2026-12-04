package com.tribunaltrack.workflow.infra.persistence;
import java.time.LocalDate; import java.util.List; import java.util.Optional; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param;
interface DeadlineJpaRepository extends JpaRepository<StatutoryDeadlineJpaEntity,Long>{
 List<StatutoryDeadlineJpaEntity> findByCaseIdOrderByDueDate(Long caseId); Optional<StatutoryDeadlineJpaEntity> findByCaseIdAndMilestone(Long caseId,String milestone);
 @Query("select d from StatutoryDeadlineJpaEntity d where d.actualDate is null and d.dueDate <= :date order by d.dueDate") List<StatutoryDeadlineJpaEntity> findIncompleteDueOnOrBefore(@Param("date") LocalDate date);
}
interface ComplianceJpaRepository extends JpaRepository<ComplianceLogJpaEntity,Long>{List<ComplianceLogJpaEntity> findByCaseIdOrderByRecordedAt(Long caseId);}
interface ExtensionJpaRepository extends JpaRepository<ExtensionRequestJpaEntity,Long>{List<ExtensionRequestJpaEntity> findByCaseIdOrderByRequestedAtDesc(Long caseId);}
