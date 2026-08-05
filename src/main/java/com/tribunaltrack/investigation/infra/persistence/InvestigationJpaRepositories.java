package com.tribunaltrack.investigation.infra.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface AccidentDetailJpaRepository extends JpaRepository<AccidentDetailJpaEntity,Long> { Optional<AccidentDetailJpaEntity> findByCaseId(Long caseId); }
interface SitePlanJpaRepository extends JpaRepository<SitePlanJpaEntity,Long> { Optional<SitePlanJpaEntity> findByCaseId(Long caseId); }
interface MechanicalInspectionJpaRepository extends JpaRepository<MechanicalInspectionJpaEntity,Long> { List<MechanicalInspectionJpaEntity> findByCaseId(Long caseId); }
interface HospitalJpaRepository extends JpaRepository<HospitalJpaEntity,Long> {}
interface TreatmentRecordJpaRepository extends JpaRepository<TreatmentRecordJpaEntity,Long> { List<TreatmentRecordJpaEntity> findByCaseId(Long caseId); }
interface VerificationReportJpaRepository extends JpaRepository<VerificationReportJpaEntity,Long> { List<VerificationReportJpaEntity> findByCaseId(Long caseId); }
