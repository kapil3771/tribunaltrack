package com.tribunaltrack.caseregistry.app;

import com.tribunaltrack.caseregistry.app.CaseCommands.PolicyDetails;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.InsurancePolicy;
import com.tribunaltrack.caseregistry.domain.model.Vehicle;
import com.tribunaltrack.caseregistry.domain.repository.InsurancePolicyRepository;
import com.tribunaltrack.caseregistry.domain.repository.VehicleRepository;
import com.tribunaltrack.caseregistry.domain.vo.Address;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Insurance policy management (Blueprint §6 Case Registry {@code InsuranceService};
 * §4 {@code insurance_policies} M:1 vehicle, unique policy_no; DD Business Domain
 * 8, Form I item 8). Records policies within a case, binds them to a vehicle in the
 * same case, and enforces global policy-number uniqueness.
 */
@Service
public class InsuranceService {

    private final InsurancePolicyRepository policyRepository;
    private final VehicleRepository vehicleRepository;
    private final CaseAccessService caseAccessService;

    public InsuranceService(
            InsurancePolicyRepository policyRepository,
            VehicleRepository vehicleRepository,
            CaseAccessService caseAccessService) {
        this.policyRepository = policyRepository;
        this.vehicleRepository = vehicleRepository;
        this.caseAccessService = caseAccessService;
    }

    /** Records a new policy within a case, optionally bound to a vehicle. */
    @Transactional
    public InsurancePolicy addPolicy(Long caseId, PolicyDetails details) {
        requireCase(caseId);
        if (details.vehicleId() != null) {
            requireVehicleInCase(details.vehicleId(), caseId);
        }
        if (details.policyNumber() != null
                && !details.policyNumber().isBlank()
                && policyRepository.existsByPolicyNumber(details.policyNumber().trim())) {
            throw new ValidationException(
                    "Policy number " + details.policyNumber() + " is already recorded");
        }
        InsurancePolicy policy = InsurancePolicy.record(
                caseId,
                details.vehicleId(),
                details.policyNumber(),
                details.period(),
                details.insurerName(),
                Address.of(details.insurerAddress()));
        return policyRepository.save(policy);
    }

    @Transactional(readOnly = true)
    public List<InsurancePolicy> listPolicies(Long caseId) {
        Case caseEntity = caseAccessService.requireCaseRead(caseId);
        List<InsurancePolicy> policies = policyRepository.findByCaseId(caseId);
        if (caseAccessService.canAccess(caseEntity)) {
            return policies;
        }
        Set<Long> scope = caseAccessService.insurerPolicyScope(caseId);
        if (scope.isEmpty()) {
            throw new AuthorizationException(
                    "You are not authorized to view insurance policies on case " + caseId);
        }
        return policies.stream().filter(policy -> scope.contains(policy.id())).toList();
    }

    @Transactional(readOnly = true)
    public InsurancePolicy getPolicy(Long caseId, Long policyId) {
        InsurancePolicy policy = requirePolicyInCase(caseId, policyId);
        Case caseEntity = caseAccessService.requireCaseRead(caseId);
        if (caseAccessService.canAccess(caseEntity)) {
            return policy;
        }
        if (!caseAccessService.insurerPolicyScope(caseId).contains(policyId)) {
            throw new AuthorizationException(
                    "You are not authorized to view insurance policy " + policyId);
        }
        return policy;
    }

    /** Updates the mutable policy details and (optionally) its vehicle binding. */
    @Transactional
    public InsurancePolicy updatePolicy(Long caseId, Long policyId, PolicyDetails details) {
        InsurancePolicy policy = requirePolicyInCase(caseId, policyId);
        caseAccessService.requireCase(caseId);
        if (details.vehicleId() != null) {
            requireVehicleInCase(details.vehicleId(), policy.caseId());
            policy.bindToVehicle(details.vehicleId());
        }
        String number = details.policyNumber() == null ? null : details.policyNumber().trim();
        if (number != null
                && !number.equals(policy.policyNumber())
                && policyRepository.existsByPolicyNumber(number)) {
            throw new ValidationException("Policy number " + number + " is already recorded");
        }
        policy.updateDetails(
                details.policyNumber(),
                details.period(),
                details.insurerName(),
                Address.of(details.insurerAddress()));
        return policyRepository.save(policy);
    }

    private InsurancePolicy requirePolicyInCase(Long caseId, Long policyId) {
        InsurancePolicy policy = policyRepository
                .findById(policyId)
                .orElseThrow(() -> ResourceNotFoundException.of("InsurancePolicy", policyId));
        caseAccessService.requireChildInCase(caseId, policy.caseId(), "InsurancePolicy", policyId);
        return policy;
    }

    private void requireVehicleInCase(Long vehicleId, Long caseId) {
        Vehicle vehicle = vehicleRepository
                .findById(vehicleId)
                .orElseThrow(() -> ResourceNotFoundException.of("Vehicle", vehicleId));
        if (!vehicle.caseId().equals(caseId)) {
            throw new ValidationException(
                    "Vehicle " + vehicleId + " does not belong to case " + caseId);
        }
    }

    private void requireCase(Long caseId) {
        caseAccessService.requireCase(caseId);
    }
}
