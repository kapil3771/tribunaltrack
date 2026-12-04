package com.tribunaltrack.appeal.infra.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface AppealJpaRepository extends JpaRepository<AppealJpaEntity, Long> {

    List<AppealJpaEntity> findByCaseIdOrderByIdAsc(Long caseId);

    Optional<AppealJpaEntity> findFirstByCaseIdAndStayGrantedOnIsNotNullAndStayLiftedOnIsNullOrderByIdDesc(
            Long caseId);
}
