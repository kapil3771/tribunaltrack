package com.tribunaltrack.caseregistry.domain.model;

import com.tribunaltrack.caseregistry.domain.vo.Address;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;

/**
 * Insurance policy entity (Blueprint §2 {@code InsurancePolicy}; §4
 * {@code insurance_policies} table, M:1 vehicle; DD Business Domain 8 "Insurance
 * Policy", Form I item 8). Captures the policy covering a vehicle: number, period
 * (the FAR records period as a single free-text range, not split start/end),
 * insurer name and address.
 *
 * <p>A policy always belongs to a case and is bound to at most one vehicle.
 * Framework-free.
 */
public final class InsurancePolicy {

    private final Long id;
    private final Long caseId;
    private Long vehicleId;
    private String policyNumber;
    private String period;
    private String insurerName;
    private Address insurerAddress;

    private InsurancePolicy(
            Long id,
            Long caseId,
            Long vehicleId,
            String policyNumber,
            String period,
            String insurerName,
            Address insurerAddress) {
        this.id = id;
        this.caseId = Objects.requireNonNull(caseId, "caseId");
        this.vehicleId = vehicleId;
        this.policyNumber = requireText(policyNumber, "Policy number", 100);
        this.period = optionalText(period, "Policy period", 100);
        this.insurerName = optionalText(insurerName, "Insurer name", 200);
        this.insurerAddress = insurerAddress;
    }

    /** Records a new policy within a case, optionally already bound to a vehicle. */
    public static InsurancePolicy record(
            Long caseId,
            Long vehicleId,
            String policyNumber,
            String period,
            String insurerName,
            Address insurerAddress) {
        return new InsurancePolicy(
                null, caseId, vehicleId, policyNumber, period, insurerName, insurerAddress);
    }

    /** Reconstitutes a persisted policy. */
    public static InsurancePolicy rehydrate(
            Long id,
            Long caseId,
            Long vehicleId,
            String policyNumber,
            String period,
            String insurerName,
            Address insurerAddress) {
        if (id == null) {
            throw new ValidationException("Persisted insurance policy requires an id");
        }
        return new InsurancePolicy(
                id, caseId, vehicleId, policyNumber, period, insurerName, insurerAddress);
    }

    /** Binds (or rebinds) this policy to a vehicle within the same case. */
    public void bindToVehicle(Long vehicleId) {
        this.vehicleId = Objects.requireNonNull(vehicleId, "vehicleId");
    }

    /** Updates the mutable policy details. */
    public void updateDetails(
            String policyNumber, String period, String insurerName, Address insurerAddress) {
        this.policyNumber = requireText(policyNumber, "Policy number", 100);
        this.period = optionalText(period, "Policy period", 100);
        this.insurerName = optionalText(insurerName, "Insurer name", 200);
        this.insurerAddress = insurerAddress;
    }

    private static String requireText(String raw, String field, int max) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException(field + " must not be blank");
        }
        return optionalText(raw, field, max);
    }

    private static String optionalText(String raw, String field, int max) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > max) {
            throw new ValidationException(field + " must not exceed " + max + " characters");
        }
        return trimmed;
    }

    public Long id() {
        return id;
    }

    public Long caseId() {
        return caseId;
    }

    public Long vehicleId() {
        return vehicleId;
    }

    public String policyNumber() {
        return policyNumber;
    }

    public String period() {
        return period;
    }

    public String insurerName() {
        return insurerName;
    }

    public Address insurerAddress() {
        return insurerAddress;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof InsurancePolicy that && id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id == null ? System.identityHashCode(this) : id.hashCode();
    }

    @Override
    public String toString() {
        return "InsurancePolicy[" + (id == null ? "new" : id) + ", " + policyNumber + "]";
    }
}
