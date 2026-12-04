package com.tribunaltrack.procedural.infra.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface HearingJpaRepository extends JpaRepository<HearingJpaEntity, Long> {

    List<HearingJpaEntity> findByCaseIdOrderByScheduledDateAscIdAsc(Long caseId);
}

interface NoticeJpaRepository extends JpaRepository<NoticeJpaEntity, Long> {

    List<NoticeJpaEntity> findByCaseIdOrderByIdAsc(Long caseId);
}

interface ReasonedOrderJpaRepository extends JpaRepository<ReasonedOrderJpaEntity, Long> {

    List<ReasonedOrderJpaEntity> findByCaseIdOrderByOrderDateAscIdAsc(Long caseId);
}

interface EvidenceRecordJpaRepository extends JpaRepository<EvidenceRecordJpaEntity, Long> {

    List<EvidenceRecordJpaEntity> findByCaseIdOrderByIdAsc(Long caseId);
}

interface ExaminationRecordJpaRepository extends JpaRepository<ExaminationRecordJpaEntity, Long> {

    List<ExaminationRecordJpaEntity> findByCaseIdOrderByIdAsc(Long caseId);
}
