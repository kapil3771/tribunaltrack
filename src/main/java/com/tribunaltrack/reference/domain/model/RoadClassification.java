package com.tribunaltrack.reference.domain.model;

import com.tribunaltrack.reference.domain.vo.CatalogueCode;
import com.tribunaltrack.shared.exception.ValidationException;

/**
 * One printed road classification — the Blueprint §2 {@code RoadClassification}
 * catalogue (DD §10.xiv, {@code Accident.RoadClassification}).
 *
 * <p>Read-only master data: {@code name} is the authoritative printed label held
 * verbatim, and the order of the catalogue is the printed order.
 */
public record RoadClassification(Long id, CatalogueCode code, String name, int sortOrder) {

    public RoadClassification {
        if (id == null) {
            throw new ValidationException("Road classification id is required");
        }
        if (code == null) {
            throw new ValidationException("Road classification code is required");
        }
        if (name == null || name.isBlank()) {
            throw new ValidationException("Road classification name is required");
        }
        if (sortOrder < 0) {
            throw new ValidationException("Road classification sort order must not be negative");
        }
    }
}
