package com.tribunaltrack.caseregistry.infra.persistence.adapter;

import com.tribunaltrack.caseregistry.domain.model.InsurancePolicy;
import com.tribunaltrack.caseregistry.domain.repository.InsurancePolicyRepository;
import com.tribunaltrack.caseregistry.infra.persistence.InsurancePolicyJpaEntity;
import com.tribunaltrack.caseregistry.infra.persistence.InsurancePolicyJpaRepository;
import com.tribunaltrack.caseregistry.infra.persistence.mapper.InsurancePolicyPersistenceMapper;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** JPA adapter implementing the {@link InsurancePolicyRepository} domain port. */
@Repository
public class InsurancePolicyRepositoryAdapter implements InsurancePolicyRepository {

    private final InsurancePolicyJpaRepository jpa;

    public InsurancePolicyRepositoryAdapter(InsurancePolicyJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public InsurancePolicy save(InsurancePolicy policy) {
        InsurancePolicyJpaEntity entity;
        if (policy.id() == null) {
            entity = InsurancePolicyPersistenceMapper.toNewEntity(policy);
        } else {
            entity = jpa.findById(policy.id())
                    .orElseGet(() -> InsurancePolicyPersistenceMapper.toNewEntity(policy));
            InsurancePolicyPersistenceMapper.applyToEntity(policy, entity);
        }
        return InsurancePolicyPersistenceMapper.toDomain(jpa.save(entity));
    }

    @Override
    public Optional<InsurancePolicy> findById(Long id) {
        return jpa.findById(id).map(InsurancePolicyPersistenceMapper::toDomain);
    }

    @Override
    public List<InsurancePolicy> findByCaseId(Long caseId) {
        return jpa.findByCaseId(caseId).stream()
                .map(InsurancePolicyPersistenceMapper::toDomain)
                .toList();
    }

    @Override
    public List<InsurancePolicy> findByVehicleId(Long vehicleId) {
        return jpa.findByVehicleId(vehicleId).stream()
                .map(InsurancePolicyPersistenceMapper::toDomain)
                .toList();
    }

    @Override
    public boolean existsByPolicyNumber(String policyNumber) {
        return jpa.existsByPolicyNumber(policyNumber);
    }

    @Override
    public void deleteById(Long id) {
        jpa.deleteById(id);
    }
}
