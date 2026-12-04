package com.tribunaltrack.caseregistry.infra.persistence;

import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data JPA repository for {@link CaseJpaEntity}. */
public interface CaseJpaRepository extends JpaRepository<CaseJpaEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CaseJpaEntity c where c.id = :id")
    Optional<CaseJpaEntity> findByIdForUpdate(@Param("id") Long id);

    Optional<CaseJpaEntity> findByFirNumberAndPoliceStation(String firNumber, String policeStation);

    boolean existsByFirNumberAndPoliceStation(String firNumber, String policeStation);
}
