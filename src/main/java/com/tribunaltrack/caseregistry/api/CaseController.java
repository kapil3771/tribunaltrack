package com.tribunaltrack.caseregistry.api;

import com.tribunaltrack.caseregistry.api.dto.CaseDashboardResponse;
import com.tribunaltrack.caseregistry.api.dto.CaseResponse;
import com.tribunaltrack.caseregistry.api.dto.CreateCaseRequest;
import com.tribunaltrack.caseregistry.api.dto.InsurancePolicyResponse;
import com.tribunaltrack.caseregistry.api.dto.PatchCaseRequest;
import com.tribunaltrack.caseregistry.api.dto.PersonResponse;
import com.tribunaltrack.caseregistry.api.dto.StakeholderResponse;
import com.tribunaltrack.caseregistry.api.dto.UpdateCaseRequest;
import com.tribunaltrack.caseregistry.api.dto.VehicleResponse;
import com.tribunaltrack.caseregistry.app.CaseCommands.AmendCase;
import com.tribunaltrack.caseregistry.app.CaseCommands.RegisterCase;
import com.tribunaltrack.caseregistry.app.CaseRegistrationService;
import com.tribunaltrack.caseregistry.app.InsuranceService;
import com.tribunaltrack.caseregistry.app.StakeholderService;
import com.tribunaltrack.caseregistry.app.VehicleService;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.shared.exception.ValidationException;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Case endpoints (Blueprint §5 Cases GET/POST/PUT/PATCH and
 * Cases/{id}/Dashboard GET). RBAC-guarded per §9; controllers hold no business
 * logic — they translate DTOs to application commands and back.
 */
@RestController
@RequestMapping("/api/v1/cases")
public class CaseController {

    private final CaseRegistrationService caseRegistrationService;
    private final StakeholderService stakeholderService;
    private final VehicleService vehicleService;
    private final InsuranceService insuranceService;

    public CaseController(
            CaseRegistrationService caseRegistrationService,
            StakeholderService stakeholderService,
            VehicleService vehicleService,
            InsuranceService insuranceService) {
        this.caseRegistrationService = caseRegistrationService;
        this.stakeholderService = stakeholderService;
        this.vehicleService = vehicleService;
        this.insuranceService = insuranceService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('CASE_READ')")
    public List<CaseResponse> list() {
        return caseRegistrationService.listCases().stream().map(CaseResponse::from).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('CASE_READ')")
    public CaseResponse get(@PathVariable Long id) {
        return CaseResponse.from(caseRegistrationService.getCase(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('CASE_CREATE')")
    public ResponseEntity<CaseResponse> create(@Valid @RequestBody CreateCaseRequest request) {
        Case created = caseRegistrationService.register(new RegisterCase(
                request.firNumber(),
                request.firDate(),
                request.policeStation(),
                request.section(),
                request.accidentDate(),
                request.accidentTime(),
                request.accidentPlace(),
                request.natureOfAccident() == null
                        ? null
                        : NatureOfAccident.from(request.natureOfAccident())));
        return ResponseEntity.created(URI.create("/api/v1/cases/" + created.id()))
                .body(CaseResponse.from(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CASE_UPDATE')")
    public CaseResponse update(
            @PathVariable Long id, @Valid @RequestBody UpdateCaseRequest request) {
        Case amended = caseRegistrationService.amend(id, new AmendCase(
                request.section(),
                request.accidentDate(),
                request.accidentTime(),
                request.accidentPlace(),
                request.natureOfAccident() == null
                        ? null
                        : NatureOfAccident.from(request.natureOfAccident())));
        return CaseResponse.from(amended);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAuthority('CASE_UPDATE')")
    public CaseResponse patch(@PathVariable Long id, @RequestBody PatchCaseRequest request) {
        if (request.status() != null) {
            throw new ValidationException(
                    "Case status is not patchable here; use the workflow transition endpoint "
                            + "POST /api/v1/cases/" + id + "/workflow/transitions");
        }
        return CaseResponse.from(caseRegistrationService.getCase(id));
    }

    @GetMapping("/{id}/dashboard")
    @PreAuthorize("hasAuthority('CASE_READ')")
    public CaseDashboardResponse dashboard(@PathVariable Long id) {
        Case caseEntity = caseRegistrationService.getCase(id);
        List<PersonResponse> persons = stakeholderService.listPersons(id).stream()
                .map(PersonResponse::from).toList();
        List<StakeholderResponse> stakeholders = stakeholderService.listStakeholders(id).stream()
                .map(StakeholderResponse::from).toList();
        List<VehicleResponse> vehicles = vehicleService.listVehicles(id).stream()
                .map(VehicleResponse::from).toList();
        List<InsurancePolicyResponse> policies = insuranceService.listPolicies(id).stream()
                .map(InsurancePolicyResponse::from).toList();
        return new CaseDashboardResponse(
                CaseResponse.from(caseEntity), persons, stakeholders, vehicles, policies);
    }
}
