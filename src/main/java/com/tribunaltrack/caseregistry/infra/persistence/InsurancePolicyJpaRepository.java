package com.tribunaltrack.caseregistry.infra.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link InsurancePolicyJpaEntity}. */
public interface InsurancePolicyJpaRepository
        extends JpaRepository<InsurancePolicyJpaEntity, Long> {

    List<InsurancePolicyJpaEntity> findByCaseId(Long caseId);

    List<InsurancePolicyJpaEntity> findByVehicleId(Long vehicleId);

    boolean existsByPolicyNumber(String policyNumber);
}
