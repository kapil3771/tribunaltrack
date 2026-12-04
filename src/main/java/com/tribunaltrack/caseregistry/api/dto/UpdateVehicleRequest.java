package com.tribunaltrack.caseregistry.api.dto;

/** Vehicle update payload (Blueprint §5). Same shape as creation. */
public record UpdateVehicleRequest(
        String registrationNumber,
        boolean offending,
        Long driverPersonId,
        Long ownerPersonId) {
}
