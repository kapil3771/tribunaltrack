package com.tribunaltrack.desktop.api.investigation.dto;

import java.time.LocalDate;

/** Mirrors the existing backend investigation capture contracts. */
public final class InvestigationRequests {
    private InvestigationRequests() {}
    public record Accident(String severity, String collisionType, String collisionNature,
            String initialObservation, String weatherCondition, String lightCondition, String accidentSpot,
            String visibility, String loadCondition1, String loadCondition2, String roadClassification, String localBody) {}
    public record Scene(LocalDate preparationDate, String collisionFromType, String roadDirection,
            Integer numberOfLanes, String roadWidth, String areaType, String roadOwningAgency,
            String structureType, String roadSurfaceType, String surfaceCondition, String carriagewayType,
            String accidentLocation, String horizontalCurve, String verticalCurve, String junctionType,
            String junctionControl, String sightDistance, String speedLimit, String roadMargins,
            String terrainType, String surfaceGradientType, Boolean physicalDividerBarrier, String medianType,
            String pedestrianInfrastructure, Boolean ongoingRoadWork, String roadMarkings, String roadSignBoard,
            String roadAccidentFactors, String detailedSitePlan) {}
    public record Mechanical(Long vehicleId, LocalDate inspectionDate, String inspectorName,
            String inspectorRegistrationNo, LocalDate signatureDate, String inspectionLocation,
            Boolean paintTransferFound, String paintTransferColour, String paintTransferLocation,
            String scratchType, String scratchLocation, String pointOfImpact, String steeringCondition,
            String wheelsCondition, String damageDescription, String findingsJson) {}
    public record Treatment(Long personId, Long hospitalId, String patientType, String patientName,
            Integer patientAge, String gender, String accidentRegisterNumber, String injurySeverity,
            LocalDate treatmentDate, String clinicalFindingsJson, String injuryHistory, String injuryDetails,
            String doctorName, String doctorRegistrationNo, String conditionAtAdmission, String treatmentGiven,
            String conditionAtDischarge, String dischargeAdvice, String remarks) {}
    public record HospitalDetails(String name, String address, String doctorName, Boolean pmjayEmpanelled,
            String state, String district, String pincode, String hospitalType, String mobile, String email,
            String policeDistrict, String policeStation) {}
    public record Verification(Long vehicleId, Boolean licenceVerified, String licenceVerificationRemarks,
            Boolean licenceSuspendedCancelled, String licenceSuspensionDetails, Boolean driverInjured,
            String driverInjuryDetails, String vehicleDrivenBy, Boolean driverUnderInfluence, String influenceDetails,
            Boolean driverCarryingMobile, String driverMobileNo, String driverMobileImei, String driverMobileMakeModel,
            Boolean driverPreviouslyInvolved, String priorCaseStatus, String priorCaseDetails, Boolean permitFitnessVerified,
            String permitFitnessRemarks, Boolean ownerReportedToInsurer, LocalDate ownerReportedDate,
            Boolean ownerProducedFledDriver, String injuryNature, String injuryDetails) {}
}
