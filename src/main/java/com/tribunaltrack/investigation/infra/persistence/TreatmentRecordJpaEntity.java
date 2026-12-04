package com.tribunaltrack.investigation.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name="treatment_records")
public class TreatmentRecordJpaEntity extends BaseEntity {
    @Column(name="case_id",nullable=false) Long caseId; @Column(name="person_id",nullable=false) Long personId; @Column(name="hospital_id") Long hospitalId;
    @Column(name="patient_type") String patientType; @Column(name="patient_name") String patientName; @Column(name="patient_age") Integer patientAge;
    String gender; @Column(name="accident_register_number") String accidentRegisterNumber; @Column(name="injury_severity") String injurySeverity;
    @Column(name="treatment_date") LocalDate treatmentDate;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name="clinical_findings_json",columnDefinition="jsonb") String clinicalFindingsJson;
    @Column(name="injury_history",columnDefinition="text") String injuryHistory; @Column(name="injury_details",columnDefinition="text") String injuryDetails;
    @Column(name="doctor_name") String doctorName; @Column(name="doctor_registration_no") String doctorRegistrationNo;
    @Column(name="condition_at_admission",columnDefinition="text") String conditionAtAdmission; @Column(name="treatment_given",columnDefinition="text") String treatmentGiven;
    @Column(name="condition_at_discharge",columnDefinition="text") String conditionAtDischarge; @Column(name="discharge_advice",columnDefinition="text") String dischargeAdvice;
    @Column(columnDefinition="text") String remarks;
}
