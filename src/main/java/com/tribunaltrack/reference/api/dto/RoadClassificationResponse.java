package com.tribunaltrack.reference.api.dto;

import com.tribunaltrack.reference.domain.model.RoadClassification;

/**
 * One road-classification catalogue entry (DD §10.xiv). {@code name} is the
 * authoritative printed label; {@code code} is the technical identifier only.
 */
public record RoadClassificationResponse(Long id, String code, String name) {

    public static RoadClassificationResponse from(RoadClassification roadClassification) {
        return new RoadClassificationResponse(roadClassification.id(), roadClassification.code().value(),
                roadClassification.name());
    }
}
