package com.tribunaltrack.caseregistry.infra.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link VehicleJpaEntity}. */
public interface VehicleJpaRepository extends JpaRepository<VehicleJpaEntity, Long> {

    List<VehicleJpaEntity> findByCaseId(Long caseId);

    boolean existsByCaseIdAndRegistrationNumber(Long caseId, String registrationNumber);
}
