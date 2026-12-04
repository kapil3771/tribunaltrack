package com.tribunaltrack.caseregistry.api.dto;

import com.tribunaltrack.caseregistry.domain.model.InsurancePolicy;

/** Insurance policy projection returned to clients. */
public record InsurancePolicyResponse(
        Long id,
        Long caseId,
        Long vehicleId,
        String policyNumber,
        String period,
        String insurerName,
        String insurerAddress) {

    public static InsurancePolicyResponse from(InsurancePolicy policy) {
        return new InsurancePolicyResponse(
                policy.id(),
                policy.caseId(),
                policy.vehicleId(),
                policy.policyNumber(),
                policy.period(),
                policy.insurerName(),
                policy.insurerAddress() == null ? null : policy.insurerAddress().value());
    }
}
