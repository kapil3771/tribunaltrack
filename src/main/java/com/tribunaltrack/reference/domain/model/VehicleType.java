package com.tribunaltrack.reference.domain.model;

import com.tribunaltrack.reference.domain.vo.CatalogueCode;
import com.tribunaltrack.shared.exception.ValidationException;

/**
 * One printed vehicle type — the Blueprint §2 {@code VehicleType} catalogue
 * (DD §48, {@code Vehicle.Type} as enumerated on Form IV).
 *
 * <p>Read-only master data: the domain API exposes no lifecycle or mutator
 * method. {@code name} is the authoritative printed label held verbatim.
 */
public record VehicleType(Long id, CatalogueCode code, String name, int sortOrder) {

    public VehicleType {
        if (id == null) {
            throw new ValidationException("Vehicle type id is required");
        }
        if (code == null) {
            throw new ValidationException("Vehicle type code is required");
        }
        if (name == null || name.isBlank()) {
            throw new ValidationException("Vehicle type name is required");
        }
        if (sortOrder < 0) {
            throw new ValidationException("Vehicle type sort order must not be negative");
        }
    }
}
