package com.tribunaltrack.caseregistry.app;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.caseregistry.app.CaseCommands.PolicyDetails;
import com.tribunaltrack.caseregistry.app.CaseCommands.RegisterCase;
import com.tribunaltrack.caseregistry.app.CaseCommands.VehicleDetails;
import com.tribunaltrack.caseregistry.app.support.*;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InsuranceServiceTest {

    private InMemoryCaseRepository caseRepository;
    private InMemoryInsurancePolicyRepository policyRepository;
    private InMemoryVehicleRepository vehicleRepository;
    private InsuranceService insuranceService;
    private VehicleService vehicleService;

    @BeforeEach
    void setUp() {
        TestPrincipals.authenticate("tester", "IO");
        caseRepository = new InMemoryCaseRepository();
        policyRepository = new InMemoryInsurancePolicyRepository();
        vehicleRepository = new InMemoryVehicleRepository();
        var caseAccess = new CaseAccessService(caseRepository);
        var caseService = new CaseRegistrationService(caseRepository, event -> {}, caseAccess);
        vehicleService = new VehicleService(
                vehicleRepository, new InMemoryPersonRepository(), caseAccess);
        insuranceService = new InsuranceService(policyRepository, vehicleRepository, caseAccess);

        caseService.register(new RegisterCase(
                "FIR-I1", null, "PS", null, LocalDate.now(), null, null, NatureOfAccident.INJURY));
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    private Long caseId() {
        return caseRepository.findAll().get(0).id();
    }

    @Test
    void shouldAddPolicy() {
        var policy = insuranceService.addPolicy(caseId(), new PolicyDetails(
                null, "POL123", "2024-2025", "ICICI Lombard", null));

        assertNotNull(policy.id());
        assertEquals(caseId(), policy.caseId());
        assertEquals("POL123", policy.policyNumber());
        assertEquals("ICICI Lombard", policy.insurerName());
    }

    @Test
    void shouldAddPolicyBoundToVehicle() {
        var vehicle = vehicleService.addVehicle(caseId(), new VehicleDetails(
                "DL01AB1234", false, null, null));

        var policy = insuranceService.addPolicy(caseId(), new PolicyDetails(
                vehicle.id(), "POL-V1", null, null, null));

        assertEquals(vehicle.id(), policy.vehicleId());
    }

    @Test
    void shouldRejectDuplicatePolicyNumber() {
        insuranceService.addPolicy(caseId(), new PolicyDetails(
                null, "POL-UNIQUE", null, null, null));

        assertThrows(ValidationException.class, () ->
                insuranceService.addPolicy(caseId(), new PolicyDetails(
                        null, "POL-UNIQUE", null, null, null)));
    }

    @Test
    void shouldRejectVehicleOutsideCase() {
        // create a second case with its own vehicle
        var case2 = caseRepository.save(com.tribunaltrack.caseregistry.domain.model.Case.register(
                com.tribunaltrack.caseregistry.domain.vo.FirIdentifier.of(
                        "OTHER", null, "Other PS", null),
                LocalDate.now(), null, null, null));
        var otherVehicle = vehicleRepository.save(
                com.tribunaltrack.caseregistry.domain.model.Vehicle.record(
                        case2.id(), null, false));

        assertThrows(ValidationException.class, () ->
                insuranceService.addPolicy(caseId(), new PolicyDetails(
                        otherVehicle.id(), "POL-CROSS", null, null, null)));
    }

    @Test
    void shouldUpdatePolicy() {
        var policy = insuranceService.addPolicy(caseId(), new PolicyDetails(
                null, "OLD-POL", null, null, null));

        var updated = insuranceService.updatePolicy(caseId(), policy.id(), new PolicyDetails(
                null, "NEW-POL", "New Period", "New Insurer", "New Address"));

        assertEquals("NEW-POL", updated.policyNumber());
        assertEquals("New Period", updated.period());
        assertEquals("New Insurer", updated.insurerName());
    }

    @Test
    void shouldUpdatePolicyWithSameNumber() {
        var policy = insuranceService.addPolicy(caseId(), new PolicyDetails(
                null, "POL-SAME", null, null, null));

        var updated = insuranceService.updatePolicy(caseId(), policy.id(), new PolicyDetails(
                null, "POL-SAME", null, null, null));

        assertEquals("POL-SAME", updated.policyNumber());
    }

    @Test
    void shouldThrowOnMissingPolicy() {
        assertThrows(ResourceNotFoundException.class, () -> insuranceService.getPolicy(caseId(), 999L));
    }
}
