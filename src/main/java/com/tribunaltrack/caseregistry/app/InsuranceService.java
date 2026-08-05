package com.tribunaltrack.caseregistry.app;

import com.tribunaltrack.caseregistry.app.CaseCommands.PolicyDetails;
import com.tribunaltrack.caseregistry.domain.model.InsurancePolicy;
import com.tribunaltrack.caseregistry.domain.model.Vehicle;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.repository.InsurancePolicyRepository;
import com.tribunaltrack.caseregistry.domain.repository.VehicleRepository;
import com.tribunaltrack.caseregistry.domain.vo.Address;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.List;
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

    private final CaseRepository caseRepository;
    private final InsurancePolicyRepository policyRepository;
    private final VehicleRepository vehicleRepository;

    public InsuranceService(
            CaseRepository caseRepository,
            InsurancePolicyRepository policyRepository,
            VehicleRepository vehicleRepository) {
        this.caseRepository = caseRepository;
        this.policyRepository = policyRepository;
        this.vehicleRepository = vehicleRepository;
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
        requireCase(caseId);
        return policyRepository.findByCaseId(caseId);
    }

    @Transactional(readOnly = true)
    public InsurancePolicy getPolicy(Long policyId) {
        return policyRepository
                .findById(policyId)
                .orElseThrow(() -> ResourceNotFoundException.of("InsurancePolicy", policyId));
    }

    /** Updates the mutable policy details and (optionally) its vehicle binding. */
    @Transactional
    public InsurancePolicy updatePolicy(Long policyId, PolicyDetails details) {
        InsurancePolicy policy = getPolicy(policyId);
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
        if (!caseRepository.findById(caseId).isPresent()) {
            throw ResourceNotFoundException.of("Case", caseId);
        }
    }
}
