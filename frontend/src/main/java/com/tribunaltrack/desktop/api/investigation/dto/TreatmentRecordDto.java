package com.tribunaltrack.desktop.api.investigation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;

/**
 * Patient treatment record returned by {@code GET /api/v1/cases/{caseId}/treatments}. Field
 * names mirror the backend {@code investigation.domain.model.TreatmentRecord} record exactly.
 * The backend omits null fields.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TreatmentRecordDto(
        Long id,
        Long caseId,
        Long personId,
        Long hospitalId,
        String patientType,
        String patientName,
        Integer patientAge,
        String gender,
        String accidentRegisterNumber,
        String injurySeverity,
        LocalDate treatmentDate,
        String clinicalFindingsJson,
        String injuryHistory,
        String injuryDetails,
        String doctorName,
        String doctorRegistrationNo,
        String conditionAtAdmission,
        String treatmentGiven,
        String conditionAtDischarge,
        String dischargeAdvice,
        String remarks) {
}
