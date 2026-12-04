package com.tribunaltrack.investigation.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity @Table(name="verification_reports")
public class VerificationReportJpaEntity extends BaseEntity {
    @Column(name="case_id",nullable=false) Long caseId; @Column(name="vehicle_id") Long vehicleId;
    @Column(name="licence_verified") Boolean licenceVerified; @Column(name="licence_verification_remarks",columnDefinition="text") String licenceVerificationRemarks;
    @Column(name="licence_suspended_cancelled") Boolean licenceSuspendedCancelled; @Column(name="licence_suspension_details",columnDefinition="text") String licenceSuspensionDetails;
    @Column(name="driver_injured") Boolean driverInjured; @Column(name="driver_injury_details",columnDefinition="text") String driverInjuryDetails;
    @Column(name="vehicle_driven_by") String vehicleDrivenBy; @Column(name="driver_under_influence") Boolean driverUnderInfluence;
    @Column(name="influence_details",columnDefinition="text") String influenceDetails; @Column(name="driver_carrying_mobile") Boolean driverCarryingMobile;
    @Column(name="driver_mobile_no") String driverMobileNo; @Column(name="driver_mobile_imei") String driverMobileImei; @Column(name="driver_mobile_make_model") String driverMobileMakeModel;
    @Column(name="driver_previously_involved") Boolean driverPreviouslyInvolved; @Column(name="prior_case_status") String priorCaseStatus; @Column(name="prior_case_details",columnDefinition="text") String priorCaseDetails;
    @Column(name="permit_fitness_verified") Boolean permitFitnessVerified; @Column(name="permit_fitness_remarks",columnDefinition="text") String permitFitnessRemarks;
    @Column(name="owner_reported_to_insurer") Boolean ownerReportedToInsurer; @Column(name="owner_reported_date") LocalDate ownerReportedDate;
    @Column(name="owner_produced_fled_driver") Boolean ownerProducedFledDriver; @Column(name="injury_nature") String injuryNature; @Column(name="injury_details",columnDefinition="text") String injuryDetails;
}
