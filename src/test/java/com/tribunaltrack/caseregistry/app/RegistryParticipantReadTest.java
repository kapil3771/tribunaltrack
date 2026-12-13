package com.tribunaltrack.caseregistry.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.CaseCommands.PolicyDetails;
import com.tribunaltrack.caseregistry.app.CaseCommands.VehicleDetails;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseParticipantRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.model.InsurancePolicy;
import com.tribunaltrack.caseregistry.domain.model.Vehicle;
import com.tribunaltrack.caseregistry.domain.repository.InsurancePolicyRepository;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.repository.VehicleRepository;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Patch E1 — participant-scoped reads for the Case Registry. Vehicles are
 * case-level; insurance policies are scoped to the assigned insurer's policy.
 * Every mutation path stays on {@code requireCase} (owner/oversight).
 */
class RegistryParticipantReadTest {

    private static final long USER_ID = 1L;

    private InMemoryCaseRepository cases;
    private InMemoryCaseParticipantRepository participants;
    private CaseAccessService access;
    private InsurancePolicyRepository policies;
    private VehicleRepository vehicles;
    private InsuranceService insurance;
    private VehicleService vehicleService;

    private Case caseA;
    private Case caseB;
    private InsurancePolicy policyFive;
    private InsurancePolicy policySix;
    private Vehicle vehicleInA;

    @BeforeEach
    void setUp() {
        cases = new InMemoryCaseRepository();
        participants = new InMemoryCaseParticipantRepository();
        access = new CaseAccessService(cases, participants);
        policies = mock(InsurancePolicyRepository.class);
        vehicles = mock(VehicleRepository.class);
        insurance = new InsuranceService(policies, vehicles, access);
        vehicleService = new VehicleService(vehicles, mock(PersonRepository.class), access);

        TestPrincipals.authenticate("io", "IO");
        caseA = cases.save(register("A/2024", "PS-A"));
        TestPrincipals.authenticate("io", "IO");
        caseB = cases.save(register("B/2024", "PS-B"));

        policyFive = InsurancePolicy.rehydrate(5L, caseA.id(), null, "P-5", null, "Ins A", null);
        policySix = InsurancePolicy.rehydrate(6L, caseA.id(), null, "P-6", null, "Ins B", null);
        InsurancePolicy policyOfB = InsurancePolicy.rehydrate(7L, caseB.id(), null, "P-7", null, "Ins C", null);
        when(policies.findByCaseId(caseA.id())).thenReturn(List.of(policyFive, policySix));
        when(policies.findById(5L)).thenReturn(Optional.of(policyFive));
        when(policies.findById(6L)).thenReturn(Optional.of(policySix));
        when(policies.findById(7L)).thenReturn(Optional.of(policyOfB));

        vehicleInA = Vehicle.rehydrate(50L, caseA.id(), null, true, null, null);
        when(vehicles.findByCaseId(caseA.id())).thenReturn(List.of(vehicleInA));
        when(vehicles.findById(50L)).thenReturn(Optional.of(vehicleInA));
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    private Case register(String fir, String ps) {
        return Case.register(FirIdentifier.of(fir, LocalDate.now(), ps, null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY);
    }

    private void assign(Long caseId, ParticipantRole role, Long policyId) {
        participants.save(CaseParticipant.assign(caseId, USER_ID, role, policyId, 2L, Instant.now()));
    }

    @Test
    void assignedInsurerSeesOnlyItsPolicy() {
        assign(caseA.id(), ParticipantRole.INSURER, 5L);
        TestPrincipals.authenticateAs(USER_ID, "ins", "INSURANCE_OFFICER");

        assertEquals(List.of(policyFive), insurance.listPolicies(caseA.id()));
        assertEquals(policyFive, insurance.getPolicy(caseA.id(), 5L));
        assertThrows(AuthorizationException.class, () -> insurance.getPolicy(caseA.id(), 6L));
    }

    @Test
    void assignedInsurerCannotCrossIntoAnotherCasePolicy() {
        assign(caseA.id(), ParticipantRole.INSURER, 5L);
        TestPrincipals.authenticateAs(USER_ID, "ins", "INSURANCE_OFFICER");
        assertThrows(ResourceNotFoundException.class, () -> insurance.getPolicy(caseA.id(), 7L));
    }

    @Test
    void slsaCannotReadInsurancePolicies() {
        assign(caseA.id(), ParticipantRole.SLSA, null);
        TestPrincipals.authenticateAs(USER_ID, "slsa", "SLSA_REP");

        assertThrows(AuthorizationException.class, () -> insurance.listPolicies(caseA.id()));
        assertThrows(AuthorizationException.class, () -> insurance.getPolicy(caseA.id(), 5L));
    }

    @Test
    void ownerAndOversightStillSeeAllPolicies() {
        TestPrincipals.authenticate("io", "IO");
        assertEquals(List.of(policyFive, policySix), insurance.listPolicies(caseA.id()));

        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertEquals(policySix, insurance.getPolicy(caseA.id(), 6L));
    }

    @Test
    void assignedParticipantCanReadVehicles() {
        assign(caseA.id(), ParticipantRole.INSURER, 5L);
        TestPrincipals.authenticateAs(USER_ID, "ins", "INSURANCE_OFFICER");
        assertEquals(List.of(vehicleInA), vehicleService.listVehicles(caseA.id()));
        assertEquals(vehicleInA, vehicleService.getVehicle(caseA.id(), 50L));
    }

    @Test
    void unassignedParticipantCannotReadVehicles() {
        TestPrincipals.authenticateAs(USER_ID, "ins", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> vehicleService.listVehicles(caseA.id()));
    }

    @Test
    void participantCannotWriteVehiclesOrPolicies() {
        assign(caseA.id(), ParticipantRole.INSURER, 5L);
        TestPrincipals.authenticateAs(USER_ID, "ins", "INSURANCE_OFFICER");

        assertThrows(AuthorizationException.class, () -> vehicleService.addVehicle(
                caseA.id(), new VehicleDetails("KA01AA0001", true, null, null)));
        assertThrows(AuthorizationException.class, () -> insurance.updatePolicy(
                caseA.id(), 5L, new PolicyDetails(null, "P-5", null, "Ins A", null)));
        assertThrows(AuthorizationException.class, () -> insurance.addPolicy(
                caseA.id(), new PolicyDetails(null, "P-9", null, "Ins A", null)));
    }
}
