package com.tribunaltrack.caseregistry.domain.model;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.caseregistry.domain.vo.RegistrationNumber;
import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class VehicleTest {

    @Test
    void shouldRecordNewVehicle() {
        var vehicle = Vehicle.record(1L, RegistrationNumber.of("DL01AB1234"), true);

        assertNull(vehicle.id());
        assertEquals(1L, vehicle.caseId());
        assertEquals("DL01AB1234", vehicle.registrationNumber().value());
        assertTrue(vehicle.isOffending());
        assertNull(vehicle.driverPersonId());
        assertNull(vehicle.ownerPersonId());
    }

    @Test
    void shouldRecordVehicleWithoutRegistration() {
        var vehicle = Vehicle.record(2L, null, false);

        assertNull(vehicle.registrationNumber());
        assertFalse(vehicle.isOffending());
    }

    @Test
    void shouldRejectRecordWithoutCaseId() {
        assertThrows(ValidationException.class, () -> Vehicle.record(null, null, false));
    }

    @Test
    void shouldRehydrateExistingVehicle() {
        var vehicle = Vehicle.rehydrate(10L, 3L, RegistrationNumber.of("MH02XY5678"), false, 20L, 21L);

        assertEquals(10L, vehicle.id());
        assertEquals(3L, vehicle.caseId());
        assertEquals("MH02XY5678", vehicle.registrationNumber().value());
        assertEquals(20L, vehicle.driverPersonId());
        assertEquals(21L, vehicle.ownerPersonId());
    }

    @Test
    void shouldRejectRehydrateWithoutId() {
        assertThrows(ValidationException.class, () -> Vehicle.rehydrate(null, 1L, null, false, null, null));
    }

    @Test
    void shouldAssignRegistration() {
        var vehicle = Vehicle.record(4L, null, false);
        vehicle.assignRegistration(RegistrationNumber.of("KA03CD9012"));

        assertEquals("KA03CD9012", vehicle.registrationNumber().value());
    }

    @Test
    void shouldMarkOffending() {
        var vehicle = Vehicle.record(5L, null, false);
        vehicle.markOffending(true);

        assertTrue(vehicle.isOffending());
    }

    @Test
    void shouldAssignDriverAndOwner() {
        var vehicle = Vehicle.record(6L, null, false);

        vehicle.assignDriver(100L);
        vehicle.assignOwner(101L);

        assertEquals(100L, vehicle.driverPersonId());
        assertEquals(101L, vehicle.ownerPersonId());
    }

    @Test
    void shouldEnforceIdEquality() {
        var v1 = Vehicle.rehydrate(77L, 1L, null, false, null, null);
        var v2 = Vehicle.rehydrate(77L, 2L, RegistrationNumber.of("TEST"), true, null, null);
        var v3 = Vehicle.rehydrate(78L, 1L, null, false, null, null);

        assertEquals(v1, v2); // same id
        assertNotEquals(v1, v3); // different id
        assertEquals(v1.hashCode(), v2.hashCode());
    }
}
