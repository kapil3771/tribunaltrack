package com.tribunaltrack.caseregistry.api.dto;

/**
 * Vehicle registration payload (Blueprint §5; Form I item 8). Registration number
 * is optional (an offending vehicle may be unregistered/unknown). Driver/owner
 * reference persons already captured within the same case.
 */
public record CreateVehicleRequest(
        String registrationNumber,
        boolean offending,
        Long driverPersonId,
        Long ownerPersonId) {
}
