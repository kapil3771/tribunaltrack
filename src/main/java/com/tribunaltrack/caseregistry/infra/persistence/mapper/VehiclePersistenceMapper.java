package com.tribunaltrack.caseregistry.infra.persistence.mapper;

import com.tribunaltrack.caseregistry.domain.model.Vehicle;
import com.tribunaltrack.caseregistry.domain.vo.RegistrationNumber;
import com.tribunaltrack.caseregistry.infra.persistence.VehicleJpaEntity;

/**
 * Maps between the {@link Vehicle} entity and its {@link VehicleJpaEntity} row.
 */
public final class VehiclePersistenceMapper {

    private VehiclePersistenceMapper() {
    }

    public static Vehicle toDomain(VehicleJpaEntity entity) {
        RegistrationNumber registration = entity.getRegistrationNumber() == null
                ? null
                : RegistrationNumber.of(entity.getRegistrationNumber());
        return Vehicle.rehydrate(
                entity.getId(),
                entity.getCaseId(),
                registration,
                entity.isOffending(),
                entity.getDriverPersonId(),
                entity.getOwnerPersonId());
    }

    public static VehicleJpaEntity toNewEntity(Vehicle vehicle) {
        VehicleJpaEntity entity = new VehicleJpaEntity();
        applyToEntity(vehicle, entity);
        return entity;
    }

    /** Copies mutable state from a domain vehicle onto an already-managed entity. */
    public static void applyToEntity(Vehicle vehicle, VehicleJpaEntity entity) {
        entity.setCaseId(vehicle.caseId());
        entity.setRegistrationNumber(
                vehicle.registrationNumber() == null ? null : vehicle.registrationNumber().value());
        entity.setOffending(vehicle.isOffending());
        entity.setDriverPersonId(vehicle.driverPersonId());
        entity.setOwnerPersonId(vehicle.ownerPersonId());
    }
}
