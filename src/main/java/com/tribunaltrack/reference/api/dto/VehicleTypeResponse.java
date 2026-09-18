package com.tribunaltrack.reference.api.dto;

import com.tribunaltrack.reference.domain.model.VehicleType;

/**
 * One vehicle-type catalogue entry (DD §48). {@code name} is the authoritative
 * printed label; {@code code} is the technical identifier only.
 */
public record VehicleTypeResponse(Long id, String code, String name) {

    public static VehicleTypeResponse from(VehicleType vehicleType) {
        return new VehicleTypeResponse(vehicleType.id(), vehicleType.code().value(), vehicleType.name());
    }
}
