package com.tribunaltrack.caseregistry.app;

import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Application-layer command inputs for the Case Registry (framework-free carriers
 * decoupling controllers/DTOs from service signatures). Grouped here to keep the
 * service surface readable given the statutory field counts.
 */
public final class CaseCommands {

    private CaseCommands() {}

    /** Inputs to register or amend a case's FIR identity and accident core. */
    public record RegisterCase(
            String firNumber,
            LocalDate firDate,
            String policeStation,
            String section,
            LocalDate accidentDate,
            LocalTime accidentTime,
            String accidentPlace,
            NatureOfAccident natureOfAccident) {}

    /** Inputs to amend the mutable accident particulars (FIR identity fixed). */
    public record AmendCase(
            String section,
            LocalDate accidentDate,
            LocalTime accidentTime,
            String accidentPlace,
            NatureOfAccident natureOfAccident) {}

    /** Inputs to record or update a person within a case. */
    public record PersonDetails(
            String name,
            String address,
            String mobile,
            String email,
            String aadhaar,
            String pan) {}

    /** Inputs to record or update a vehicle within a case. */
    public record VehicleDetails(
            String registrationNumber,
            boolean offending,
            Long driverPersonId,
            Long ownerPersonId) {}

    /** Inputs to record or update an insurance policy within a case. */
    public record PolicyDetails(
            Long vehicleId,
            String policyNumber,
            String period,
            String insurerName,
            String insurerAddress) {}
}
