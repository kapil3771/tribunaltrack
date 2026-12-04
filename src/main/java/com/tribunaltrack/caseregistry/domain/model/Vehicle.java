package com.tribunaltrack.caseregistry.domain.model;

import com.tribunaltrack.caseregistry.domain.vo.RegistrationNumber;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;

/**
 * Vehicle entity (Blueprint §2 {@code Vehicle}; §4 {@code vehicles} table, M:1
 * case, refs driver/owner persons; DD Business Domain 5 "Vehicle", Form I item 8).
 * The FAR's item-8 table repeats per vehicle, with Vehicle 1 structurally
 * designated the offending vehicle.
 *
 * <p>Holds the registration number (optional — the offending vehicle may be
 * unregistered/unknown per DD Accident item 5) and references to the driver and
 * owner {@link Person}s (nullable until captured). Framework-free.
 */
public final class Vehicle {

    private final Long id;
    private final Long caseId;
    private RegistrationNumber registrationNumber;
    private boolean offending;
    private Long driverPersonId;
    private Long ownerPersonId;

    private Vehicle(
            Long id,
            Long caseId,
            RegistrationNumber registrationNumber,
            boolean offending,
            Long driverPersonId,
            Long ownerPersonId) {
        this.id = id;
        this.caseId = Objects.requireNonNull(caseId, "caseId");
        this.registrationNumber = registrationNumber;
        this.offending = offending;
        this.driverPersonId = driverPersonId;
        this.ownerPersonId = ownerPersonId;
    }

    /** Records a new vehicle within a case. */
    public static Vehicle record(
            Long caseId, RegistrationNumber registrationNumber, boolean offending) {
        if (caseId == null) {
            throw new ValidationException("A vehicle must belong to a case");
        }
        return new Vehicle(null, caseId, registrationNumber, offending, null, null);
    }

    /** Reconstitutes a persisted vehicle. */
    public static Vehicle rehydrate(
            Long id,
            Long caseId,
            RegistrationNumber registrationNumber,
            boolean offending,
            Long driverPersonId,
            Long ownerPersonId) {
        if (id == null) {
            throw new ValidationException("Persisted vehicle requires an id");
        }
        return new Vehicle(id, caseId, registrationNumber, offending, driverPersonId, ownerPersonId);
    }

    /** Sets or clears the vehicle's registration number. */
    public void assignRegistration(RegistrationNumber registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    /** Marks (or unmarks) this vehicle as the offending vehicle. */
    public void markOffending(boolean offending) {
        this.offending = offending;
    }

    /** Binds the driver of this vehicle to a person within the same case. */
    public void assignDriver(Long driverPersonId) {
        this.driverPersonId = driverPersonId;
    }

    /** Binds the owner of this vehicle to a person within the same case. */
    public void assignOwner(Long ownerPersonId) {
        this.ownerPersonId = ownerPersonId;
    }

    public Long id() {
        return id;
    }

    public Long caseId() {
        return caseId;
    }

    public RegistrationNumber registrationNumber() {
        return registrationNumber;
    }

    public boolean isOffending() {
        return offending;
    }

    public Long driverPersonId() {
        return driverPersonId;
    }

    public Long ownerPersonId() {
        return ownerPersonId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Vehicle that && id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id == null ? System.identityHashCode(this) : id.hashCode();
    }

    @Override
    public String toString() {
        return "Vehicle[" + (id == null ? "new" : id)
                + ", reg=" + (registrationNumber == null ? "?" : registrationNumber) + "]";
    }
}
