package com.tribunaltrack.caseregistry.api;

import com.tribunaltrack.caseregistry.api.dto.CreateVehicleRequest;
import com.tribunaltrack.caseregistry.api.dto.UpdateVehicleRequest;
import com.tribunaltrack.caseregistry.api.dto.VehicleResponse;
import com.tribunaltrack.caseregistry.app.CaseCommands.VehicleDetails;
import com.tribunaltrack.caseregistry.app.VehicleService;
import com.tribunaltrack.caseregistry.domain.model.Vehicle;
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
 * Vehicle endpoints (Blueprint §5 Vehicles). Tracks each vehicle involved in the
 * accident; at most one is the offending vehicle. Driver and owner references are
 * optional and must belong to the same case's person register. RBAC-guarded (§9).
 */
@RestController
@RequestMapping("/api/v1/cases/{caseId}/vehicles")
public class VehicleController {

    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('VEHICLE_READ')")
    public List<VehicleResponse> list(@PathVariable Long caseId) {
        return vehicleService.listVehicles(caseId).stream().map(VehicleResponse::from).toList();
    }

    @GetMapping("/{vehicleId}")
    @PreAuthorize("hasAuthority('VEHICLE_READ')")
    public VehicleResponse get(@PathVariable Long caseId, @PathVariable Long vehicleId) {
        return VehicleResponse.from(vehicleService.getVehicle(caseId, vehicleId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('VEHICLE_CREATE')")
    public ResponseEntity<VehicleResponse> create(
            @PathVariable Long caseId, @Valid @RequestBody CreateVehicleRequest request) {
        Vehicle created = vehicleService.addVehicle(caseId, new VehicleDetails(
                request.registrationNumber(),
                request.offending(),
                request.driverPersonId(),
                request.ownerPersonId()));
        return ResponseEntity.created(
                        URI.create("/api/v1/cases/" + caseId + "/vehicles/" + created.id()))
                .body(VehicleResponse.from(created));
    }

    @PutMapping("/{vehicleId}")
    @PreAuthorize("hasAuthority('VEHICLE_UPDATE')")
    public VehicleResponse update(
            @PathVariable Long caseId,
            @PathVariable Long vehicleId,
            @Valid @RequestBody UpdateVehicleRequest request) {
        Vehicle updated = vehicleService.updateVehicle(caseId, vehicleId, new VehicleDetails(
                request.registrationNumber(),
                request.offending(),
                request.driverPersonId(),
                request.ownerPersonId()));
        return VehicleResponse.from(updated);
    }
}
