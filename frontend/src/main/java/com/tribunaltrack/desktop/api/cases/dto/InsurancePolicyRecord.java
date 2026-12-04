package com.tribunaltrack.desktop.api.cases.dto;

/** Policy choices are loaded only from the selected case's scoped insurance endpoint. */
public record InsurancePolicyRecord(Long id, Long caseId, Long vehicleId, String policyNumber,
        String period, String insurerName, String insurerAddress) {
    @Override
    public String toString() {
        return (policyNumber == null ? "Policy #" + id : policyNumber)
                + (insurerName == null ? "" : " — " + insurerName);
    }
}
