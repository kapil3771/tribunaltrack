package com.tribunaltrack.postaward.infra.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface PostAwardObligationJpaRepository
        extends JpaRepository<PostAwardObligationJpaEntity, Long> {

    List<PostAwardObligationJpaEntity> findByCaseIdOrderByIdAsc(Long caseId);

    List<PostAwardObligationJpaEntity> findByAwardIdOrderByIdAsc(Long awardId);
}
