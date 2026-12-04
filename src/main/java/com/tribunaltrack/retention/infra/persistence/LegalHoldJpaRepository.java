package com.tribunaltrack.retention.infra.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface LegalHoldJpaRepository extends JpaRepository<LegalHoldJpaEntity, Long> {

    List<LegalHoldJpaEntity> findBySubjectTypeAndSubjectIdOrderByIdAsc(String subjectType, String subjectId);
}
