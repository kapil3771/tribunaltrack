package com.tribunaltrack.caseregistry.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * JPA row mapping for the {@code vehicles} table (Blueprint §4, M:1 case; refs
 * driver_person_id, owner_person_id as plain FKs; unique registration_no per case).
 */
@Entity
@Table(name = "vehicles")
public class VehicleJpaEntity extends BaseEntity {

    @Column(name = "case_id", nullable = false)
    private Long caseId;

    @Column(name = "registration_number", length = 20)
    private String registrationNumber;

    @Column(name = "is_offending", nullable = false)
    private boolean offending;

    @Column(name = "driver_person_id")
    private Long driverPersonId;

    @Column(name = "owner_person_id")
    private Long ownerPersonId;

    public VehicleJpaEntity() {
    }

    public Long getCaseId() {
        return caseId;
    }

    public void setCaseId(Long caseId) {
        this.caseId = caseId;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public boolean isOffending() {
        return offending;
    }

    public void setOffending(boolean offending) {
        this.offending = offending;
    }

    public Long getDriverPersonId() {
        return driverPersonId;
    }

    public void setDriverPersonId(Long driverPersonId) {
        this.driverPersonId = driverPersonId;
    }

    public Long getOwnerPersonId() {
        return ownerPersonId;
    }

    public void setOwnerPersonId(Long ownerPersonId) {
        this.ownerPersonId = ownerPersonId;
    }
}
