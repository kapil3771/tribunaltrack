package com.tribunaltrack.investigation.domain.model;

import com.tribunaltrack.shared.exception.ValidationException;
import java.time.LocalDate;

/** DAR investigation verification findings for licence, vehicle and driver facts. */
public record VerificationReport(Long id, Long caseId, Long vehicleId, Boolean licenceVerified,
        String licenceVerificationRemarks, Boolean licenceSuspendedCancelled,
        String licenceSuspensionDetails, Boolean driverInjured, String driverInjuryDetails,
        String vehicleDrivenBy, Boolean driverUnderInfluence, String influenceDetails,
        Boolean driverCarryingMobile, String driverMobileNo, String driverMobileImei,
        String driverMobileMakeModel, Boolean driverPreviouslyInvolved, String priorCaseStatus,
        String priorCaseDetails, Boolean permitFitnessVerified, String permitFitnessRemarks,
        Boolean ownerReportedToInsurer, LocalDate ownerReportedDate, Boolean ownerProducedFledDriver,
        String injuryNature, String injuryDetails) {
    public VerificationReport {
        if (caseId == null) throw new ValidationException("Verification report must belong to a case");
    }
    public static VerificationReport record(Long caseId, Long vehicleId, Boolean licenceVerified,
            String licenceVerificationRemarks, Boolean licenceSuspendedCancelled,
            String licenceSuspensionDetails, Boolean driverInjured, String driverInjuryDetails,
            String vehicleDrivenBy, Boolean driverUnderInfluence, String influenceDetails,
            Boolean driverCarryingMobile, String driverMobileNo, String driverMobileImei,
            String driverMobileMakeModel, Boolean driverPreviouslyInvolved, String priorCaseStatus,
            String priorCaseDetails, Boolean permitFitnessVerified, String permitFitnessRemarks,
            Boolean ownerReportedToInsurer, LocalDate ownerReportedDate, Boolean ownerProducedFledDriver,
            String injuryNature, String injuryDetails) {
        return new VerificationReport(null, caseId, vehicleId, licenceVerified, licenceVerificationRemarks,
                licenceSuspendedCancelled, licenceSuspensionDetails, driverInjured, driverInjuryDetails,
                vehicleDrivenBy, driverUnderInfluence, influenceDetails, driverCarryingMobile,
                driverMobileNo, driverMobileImei, driverMobileMakeModel, driverPreviouslyInvolved,
                priorCaseStatus, priorCaseDetails, permitFitnessVerified, permitFitnessRemarks,
                ownerReportedToInsurer, ownerReportedDate, ownerProducedFledDriver, injuryNature,
                injuryDetails);
    }
}
