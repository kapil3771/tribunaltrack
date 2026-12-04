package com.tribunaltrack.investigation.domain.model;

import com.tribunaltrack.shared.exception.ValidationException;
import java.time.LocalDate;

/** Patient treatment, injury history and discharge information. */
public record TreatmentRecord(Long id, Long caseId, Long personId, Long hospitalId,
        String patientType, String patientName, Integer patientAge, String gender,
        String accidentRegisterNumber, String injurySeverity, LocalDate treatmentDate,
        String clinicalFindingsJson, String injuryHistory, String injuryDetails,
        String doctorName, String doctorRegistrationNo, String conditionAtAdmission,
        String treatmentGiven, String conditionAtDischarge, String dischargeAdvice,
        String remarks) {
    public TreatmentRecord {
        if (caseId == null || personId == null)
            throw new ValidationException("Treatment record requires a case and person");
    }
    public static TreatmentRecord record(Long caseId, Long personId, Long hospitalId,
            String patientType, String patientName, Integer patientAge, String gender,
            String accidentRegisterNumber, String injurySeverity, LocalDate treatmentDate,
            String clinicalFindingsJson, String injuryHistory, String injuryDetails,
            String doctorName, String doctorRegistrationNo, String conditionAtAdmission,
            String treatmentGiven, String conditionAtDischarge, String dischargeAdvice,
            String remarks) {
        return new TreatmentRecord(null, caseId, personId, hospitalId, patientType, patientName,
                patientAge, gender, accidentRegisterNumber, injurySeverity, treatmentDate,
                clinicalFindingsJson, injuryHistory, injuryDetails, doctorName, doctorRegistrationNo,
                conditionAtAdmission, treatmentGiven, conditionAtDischarge, dischargeAdvice, remarks);
    }
}
