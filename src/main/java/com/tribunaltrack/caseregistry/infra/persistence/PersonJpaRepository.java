package com.tribunaltrack.caseregistry.infra.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link PersonJpaEntity}. */
public interface PersonJpaRepository extends JpaRepository<PersonJpaEntity, Long> {

    List<PersonJpaEntity> findByCaseId(Long caseId);
}
