package com.tribunaltrack.caseregistry.domain.repository;

import com.tribunaltrack.caseregistry.domain.model.InsurancePolicy;
import java.util.List;
import java.util.Optional;

/** Repository port for {@link InsurancePolicy} entities scoped to a case. */
public interface InsurancePolicyRepository {

    InsurancePolicy save(InsurancePolicy policy);

    Optional<InsurancePolicy> findById(Long id);

    List<InsurancePolicy> findByCaseId(Long caseId);

    List<InsurancePolicy> findByVehicleId(Long vehicleId);

    boolean existsByPolicyNumber(String policyNumber);

    void deleteById(Long id);
}
