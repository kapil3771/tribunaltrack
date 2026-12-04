package com.tribunaltrack.desktop.api.investigation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;

/**
 * Mechanical inspection returned by {@code GET /api/v1/cases/{caseId}/mechanical-inspections}.
 * Field names mirror the backend {@code investigation.domain.model.MechanicalInspection}
 * record exactly. Null fields are omitted by the backend.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MechanicalInspectionRecord(
        Long id,
        Long caseId,
        Long vehicleId,
        LocalDate inspectionDate,
        String inspectorName,
        String inspectorRegistrationNo,
        LocalDate signatureDate,
        String inspectionLocation,
        Boolean paintTransferFound,
        String paintTransferColour,
        String paintTransferLocation,
        String scratchType,
        String scratchLocation,
        String pointOfImpact,
        String steeringCondition,
        String wheelsCondition,
        String damageDescription,
        String findingsJson) {
}
