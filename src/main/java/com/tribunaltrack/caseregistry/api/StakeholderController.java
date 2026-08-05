package com.tribunaltrack.caseregistry.api;

import com.tribunaltrack.caseregistry.api.dto.AssignRoleRequest;
import com.tribunaltrack.caseregistry.api.dto.CreateStakeholderRequest;
import com.tribunaltrack.caseregistry.api.dto.PersonResponse;
import com.tribunaltrack.caseregistry.api.dto.StakeholderResponse;
import com.tribunaltrack.caseregistry.api.dto.UpdateStakeholderRequest;
import com.tribunaltrack.caseregistry.app.CaseCommands.PersonDetails;
import com.tribunaltrack.caseregistry.app.StakeholderService;
import com.tribunaltrack.caseregistry.domain.model.Person;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Stakeholder endpoints (Blueprint §5 Stakeholders GET/POST/PUT/DELETE), nested
 * under a case. Persons are created within a case's boundary and linked through
 * roles; role links are added and removed rather than mutated. RBAC-guarded (§9).
 */
@RestController
@RequestMapping("/api/v1/cases/{caseId}/stakeholders")
public class StakeholderController {

    private final StakeholderService stakeholderService;

    public StakeholderController(StakeholderService stakeholderService) {
        this.stakeholderService = stakeholderService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('STAKEHOLDER_READ')")
    public List<StakeholderResponse> list(@PathVariable Long caseId) {
        return stakeholderService.listStakeholders(caseId).stream()
                .map(StakeholderResponse::from).toList();
    }

    @GetMapping("/persons")
    @PreAuthorize("hasAuthority('STAKEHOLDER_READ')")
    public List<PersonResponse> listPersons(@PathVariable Long caseId) {
        return stakeholderService.listPersons(caseId).stream().map(PersonResponse::from).toList();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('STAKEHOLDER_CREATE')")
    public ResponseEntity<PersonResponse> create(
            @PathVariable Long caseId, @Valid @RequestBody CreateStakeholderRequest request) {
        Person created = stakeholderService.addStakeholder(caseId, request.role(), new PersonDetails(
                request.name(),
                request.address(),
                request.mobile(),
                request.email(),
                request.aadhaar(),
                request.pan()));
        return ResponseEntity.created(
                        URI.create("/api/v1/cases/" + caseId + "/stakeholders/persons/" + created.id()))
                .body(PersonResponse.from(created));
    }

    @PutMapping("/persons/{personId}")
    @PreAuthorize("hasAuthority('STAKEHOLDER_UPDATE')")
    public PersonResponse update(
            @PathVariable Long caseId,
            @PathVariable Long personId,
            @Valid @RequestBody UpdateStakeholderRequest request) {
        Person updated = stakeholderService.updatePerson(personId, new PersonDetails(
                request.name(),
                request.address(),
                request.mobile(),
                request.email(),
                request.aadhaar(),
                request.pan()));
        return PersonResponse.from(updated);
    }

    @PostMapping("/persons/{personId}/roles")
    @PreAuthorize("hasAuthority('STAKEHOLDER_UPDATE')")
    public ResponseEntity<StakeholderResponse> assignRole(
            @PathVariable Long caseId,
            @PathVariable Long personId,
            @Valid @RequestBody AssignRoleRequest request) {
        return ResponseEntity.status(201)
                .body(StakeholderResponse.from(
                        stakeholderService.assignRole(personId, request.role())));
    }

    @DeleteMapping("/persons/{personId}/roles/{role}")
    @PreAuthorize("hasAuthority('STAKEHOLDER_DELETE')")
    public ResponseEntity<Void> removeRole(
            @PathVariable Long caseId,
            @PathVariable Long personId,
            @PathVariable String role) {
        stakeholderService.removeRole(caseId, personId, role);
        return ResponseEntity.noContent().build();
    }
}
