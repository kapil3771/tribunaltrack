package com.tribunaltrack.investigation.domain.model;

import com.tribunaltrack.shared.exception.ValidationException;

/** Accident circumstances and classification captured during investigation. */
public record AccidentDetail(Long id, Long caseId, String severity, String collisionType,
        String collisionNature, String initialObservation, String weatherCondition,
        String lightCondition, String accidentSpot, String visibility, String loadCondition1,
        String loadCondition2, String roadClassification, String localBody) {
    public AccidentDetail {
        if (caseId == null) throw new ValidationException("Accident details must belong to a case");
    }
    public static AccidentDetail record(Long caseId, String severity, String collisionType,
            String collisionNature, String initialObservation, String weatherCondition,
            String lightCondition, String accidentSpot, String visibility, String loadCondition1,
            String loadCondition2, String roadClassification, String localBody) {
        return new AccidentDetail(null, caseId, severity, collisionType, collisionNature,
                initialObservation, weatherCondition, lightCondition, accidentSpot, visibility,
                loadCondition1, loadCondition2, roadClassification, localBody);
    }
}
