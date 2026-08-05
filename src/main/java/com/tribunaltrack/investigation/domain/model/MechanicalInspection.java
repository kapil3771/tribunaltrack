package com.tribunaltrack.investigation.domain.model;

import com.tribunaltrack.shared.exception.ValidationException;
import java.time.LocalDate;

/** Mechanical inspection header and statutory inspection findings. */
public record MechanicalInspection(Long id, Long caseId, Long vehicleId, LocalDate inspectionDate,
        String inspectorName, String inspectorRegistrationNo, LocalDate signatureDate,
        String inspectionLocation, Boolean paintTransferFound, String paintTransferColour,
        String paintTransferLocation, String scratchType, String scratchLocation,
        String pointOfImpact, String steeringCondition, String wheelsCondition,
        String damageDescription, String findingsJson) {
    public MechanicalInspection {
        if (caseId == null || vehicleId == null)
            throw new ValidationException("Mechanical inspection requires a case and vehicle");
    }
    public static MechanicalInspection record(Long caseId, Long vehicleId, LocalDate inspectionDate,
            String inspectorName, String inspectorRegistrationNo, LocalDate signatureDate,
            String inspectionLocation, Boolean paintTransferFound, String paintTransferColour,
            String paintTransferLocation, String scratchType, String scratchLocation,
            String pointOfImpact, String steeringCondition, String wheelsCondition,
            String damageDescription, String findingsJson) {
        return new MechanicalInspection(null, caseId, vehicleId, inspectionDate, inspectorName,
                inspectorRegistrationNo, signatureDate, inspectionLocation, paintTransferFound,
                paintTransferColour, paintTransferLocation, scratchType, scratchLocation,
                pointOfImpact, steeringCondition, wheelsCondition, damageDescription, findingsJson);
    }
}
