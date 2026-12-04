package com.tribunaltrack.caseregistry.api;

import com.tribunaltrack.caseregistry.api.dto.CreateInsurancePolicyRequest;
import com.tribunaltrack.caseregistry.api.dto.InsurancePolicyResponse;
import com.tribunaltrack.caseregistry.api.dto.UpdateInsurancePolicyRequest;
import com.tribunaltrack.caseregistry.app.CaseCommands.PolicyDetails;
import com.tribunaltrack.caseregistry.app.InsuranceService;
import com.tribunaltrack.caseregistry.domain.model.InsurancePolicy;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Insurance policy endpoints (Blueprint §5 Insurance). Policies may be registered
 * independently or linked to a vehicle. Policy-number uniqueness is globally enforced
 * for statutory integrity. RBAC-guarded (§9).
 */
@RestController
@RequestMapping("/api/v1/cases/{caseId}/insurance")
public class InsurancePolicyController {

    private final InsuranceService insuranceService;

    public InsurancePolicyController(InsuranceService insuranceService) {
        this.insuranceService = insuranceService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('INSURANCE_READ')")
    public List<InsurancePolicyResponse> list(@PathVariable Long caseId) {
        return insuranceService.listPolicies(caseId).stream()
                .map(InsurancePolicyResponse::from).toList();
    }

    @GetMapping("/{policyId}")
    @PreAuthorize("hasAuthority('INSURANCE_READ')")
    public InsurancePolicyResponse get(@PathVariable Long caseId, @PathVariable Long policyId) {
        return InsurancePolicyResponse.from(insuranceService.getPolicy(caseId, policyId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('INSURANCE_CREATE')")
    public ResponseEntity<InsurancePolicyResponse> create(
            @PathVariable Long caseId, @Valid @RequestBody CreateInsurancePolicyRequest request) {
        InsurancePolicy created = insuranceService.addPolicy(caseId, new PolicyDetails(
                request.vehicleId(),
                request.policyNumber(),
                request.period(),
                request.insurerName(),
                request.insurerAddress()));
        return ResponseEntity.created(
                        URI.create("/api/v1/cases/" + caseId + "/insurance/" + created.id()))
                .body(InsurancePolicyResponse.from(created));
    }

    @PutMapping("/{policyId}")
    @PreAuthorize("hasAuthority('INSURANCE_UPDATE')")
    public InsurancePolicyResponse update(
            @PathVariable Long caseId,
            @PathVariable Long policyId,
            @Valid @RequestBody UpdateInsurancePolicyRequest request) {
        InsurancePolicy updated = insuranceService.updatePolicy(caseId, policyId, new PolicyDetails(
                request.vehicleId(),
                request.policyNumber(),
                request.period(),
                request.insurerName(),
                request.insurerAddress()));
        return InsurancePolicyResponse.from(updated);
    }
}
