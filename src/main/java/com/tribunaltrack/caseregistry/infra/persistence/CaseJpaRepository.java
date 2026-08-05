package com.tribunaltrack.caseregistry.infra.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link CaseJpaEntity}. */
public interface CaseJpaRepository extends JpaRepository<CaseJpaEntity, Long> {

    Optional<CaseJpaEntity> findByFirNumberAndPoliceStation(String firNumber, String policeStation);

    boolean existsByFirNumberAndPoliceStation(String firNumber, String policeStation);
}
