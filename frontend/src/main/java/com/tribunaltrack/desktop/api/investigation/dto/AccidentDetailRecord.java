package com.tribunaltrack.desktop.api.investigation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Accident circumstances returned by {@code GET /api/v1/cases/{caseId}/accident-details}.
 * Field names mirror the backend {@code investigation.domain.model.AccidentDetail} record
 * exactly. The backend omits null fields (Jackson {@code non_null} inclusion), so every
 * component may be absent.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AccidentDetailRecord(
        Long id,
        Long caseId,
        String severity,
        String collisionType,
        String collisionNature,
        String initialObservation,
        String weatherCondition,
        String lightCondition,
        String accidentSpot,
        String visibility,
        String loadCondition1,
        String loadCondition2,
        String roadClassification,
        String localBody) {
}
