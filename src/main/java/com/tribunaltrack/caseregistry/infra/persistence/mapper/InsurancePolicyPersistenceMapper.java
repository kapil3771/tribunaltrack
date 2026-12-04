package com.tribunaltrack.caseregistry.infra.persistence.mapper;

import com.tribunaltrack.caseregistry.domain.model.InsurancePolicy;
import com.tribunaltrack.caseregistry.domain.vo.Address;
import com.tribunaltrack.caseregistry.infra.persistence.InsurancePolicyJpaEntity;

/**
 * Maps between the {@link InsurancePolicy} entity and its
 * {@link InsurancePolicyJpaEntity} row.
 */
public final class InsurancePolicyPersistenceMapper {

    private InsurancePolicyPersistenceMapper() {
    }

    public static InsurancePolicy toDomain(InsurancePolicyJpaEntity entity) {
        return InsurancePolicy.rehydrate(
                entity.getId(),
                entity.getCaseId(),
                entity.getVehicleId(),
                entity.getPolicyNumber(),
                entity.getPeriod(),
                entity.getInsurerName(),
                Address.of(entity.getInsurerAddress()));
    }

    public static InsurancePolicyJpaEntity toNewEntity(InsurancePolicy policy) {
        InsurancePolicyJpaEntity entity = new InsurancePolicyJpaEntity();
        applyToEntity(policy, entity);
        return entity;
    }

    /** Copies mutable state from a domain policy onto an already-managed entity. */
    public static void applyToEntity(InsurancePolicy policy, InsurancePolicyJpaEntity entity) {
        entity.setCaseId(policy.caseId());
        entity.setVehicleId(policy.vehicleId());
        entity.setPolicyNumber(policy.policyNumber());
        entity.setPeriod(policy.period());
        entity.setInsurerName(policy.insurerName());
        entity.setInsurerAddress(
                policy.insurerAddress() == null ? null : policy.insurerAddress().value());
    }
}
