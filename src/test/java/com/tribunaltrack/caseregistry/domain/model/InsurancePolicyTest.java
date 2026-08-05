package com.tribunaltrack.caseregistry.domain.model;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.caseregistry.domain.vo.Address;
import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class InsurancePolicyTest {

    @Test
    void shouldRecordNewPolicy() {
        var policy = InsurancePolicy.record(
                1L,
                10L,
                "POL123456",
                "2024-01-01 to 2025-01-01",
                "National Insurance",
                Address.of("Insurance Tower, Delhi"));

        assertNull(policy.id());
        assertEquals(1L, policy.caseId());
        assertEquals(10L, policy.vehicleId());
        assertEquals("POL123456", policy.policyNumber());
        assertEquals("2024-01-01 to 2025-01-01", policy.period());
        assertEquals("National Insurance", policy.insurerName());
        assertEquals("Insurance Tower, Delhi", policy.insurerAddress().value());
    }

    @Test
    void shouldRecordPolicyWithoutVehicle() {
        var policy = InsurancePolicy.record(2L, null, "POL999", null, null, null);

        assertNull(policy.vehicleId());
        assertNull(policy.period());
        assertNull(policy.insurerAddress());
    }

    @Test
    void shouldRejectRecordWithoutCaseId() {
        assertThrows(NullPointerException.class,
                () -> InsurancePolicy.record(null, null, "POL000", null, null, null));
    }

    @Test
    void shouldRejectRecordWithoutPolicyNumber() {
        assertThrows(ValidationException.class,
                () -> InsurancePolicy.record(1L, null, null, null, null, null));
    }

    @Test
    void shouldRehydrateExistingPolicy() {
        var policy = InsurancePolicy.rehydrate(
                50L, 5L, 20L, "POL777", "Period", "Insurer", Address.of("Address"));

        assertEquals(50L, policy.id());
        assertEquals(5L, policy.caseId());
        assertEquals(20L, policy.vehicleId());
    }

    @Test
    void shouldRejectRehydrateWithoutId() {
        assertThrows(ValidationException.class,
                () -> InsurancePolicy.rehydrate(null, 1L, null, "POL", null, null, null));
    }

    @Test
    void shouldBindToVehicle() {
        var policy = InsurancePolicy.record(3L, null, "POL111", null, null, null);

        policy.bindToVehicle(99L);

        assertEquals(99L, policy.vehicleId());
    }

    @Test
    void shouldUpdateDetails() {
        var policy = InsurancePolicy.record(4L, null, "OLD", null, null, null);

        policy.updateDetails("NEW123", "New Period", "New Insurer", Address.of("New Address"));

        assertEquals("NEW123", policy.policyNumber());
        assertEquals("New Period", policy.period());
        assertEquals("New Insurer", policy.insurerName());
        assertEquals("New Address", policy.insurerAddress().value());
    }

    @Test
    void shouldEnforceIdEquality() {
        var p1 = InsurancePolicy.rehydrate(66L, 1L, null, "A", null, null, null);
        var p2 = InsurancePolicy.rehydrate(66L, 2L, null, "B", null, null, null);
        var p3 = InsurancePolicy.rehydrate(67L, 1L, null, "A", null, null, null);

        assertEquals(p1, p2); // same id
        assertNotEquals(p1, p3); // different id
        assertEquals(p1.hashCode(), p2.hashCode());
    }
}
