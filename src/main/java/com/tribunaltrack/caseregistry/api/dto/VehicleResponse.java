package com.tribunaltrack.caseregistry.api.dto;

import com.tribunaltrack.caseregistry.domain.model.Vehicle;

/** Vehicle projection returned to clients. */
public record VehicleResponse(
        Long id,
        Long caseId,
        String registrationNumber,
        boolean offending,
        Long driverPersonId,
        Long ownerPersonId) {

    public static VehicleResponse from(Vehicle vehicle) {
        return new VehicleResponse(
                vehicle.id(),
                vehicle.caseId(),
                vehicle.registrationNumber() == null ? null : vehicle.registrationNumber().value(),
                vehicle.isOffending(),
                vehicle.driverPersonId(),
                vehicle.ownerPersonId());
    }
}
