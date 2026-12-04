package com.tribunaltrack.desktop.api.investigation.dto;

import java.time.LocalDate;

public record VerificationRecord(Long id, Long caseId, Long vehicleId, Boolean licenceVerified,
        String licenceVerificationRemarks, Boolean licenceSuspendedCancelled, String licenceSuspensionDetails,
        Boolean driverInjured, String driverInjuryDetails, String vehicleDrivenBy, Boolean driverUnderInfluence,
        String influenceDetails, Boolean driverCarryingMobile, String driverMobileNo, String driverMobileImei,
        String driverMobileMakeModel, Boolean driverPreviouslyInvolved, String priorCaseStatus, String priorCaseDetails,
        Boolean permitFitnessVerified, String permitFitnessRemarks, Boolean ownerReportedToInsurer,
        LocalDate ownerReportedDate, Boolean ownerProducedFledDriver, String injuryNature, String injuryDetails) {}
