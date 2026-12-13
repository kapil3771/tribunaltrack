package com.tribunaltrack.caseregistry.app;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.caseregistry.app.CaseCommands.PersonDetails;
import com.tribunaltrack.caseregistry.app.CaseCommands.PolicyDetails;
import com.tribunaltrack.caseregistry.app.CaseCommands.VehicleDetails;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseStakeholderRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryInsurancePolicyRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryPersonRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryVehicleRepository;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.vo.ContactInfo;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.audit.app.AuditService;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Behavioral cross-case isolation tests for the Case Registry (TT-CRIT-002): a
 * principal that registered Case A cannot read or mutate Case B, whether by the
 * case id itself or by a child resource id addressed under a different case path.
 */
class CaseRegistryCrossCaseTest {

    private InMemoryCaseRepository cases;
    private InMemoryPersonRepository persons;
    private InMemoryVehicleRepository vehicles;
    private InMemoryInsurancePolicyRepository policies;
    private CaseAccessService access;
    private CaseRegistrationService caseService;
    private StakeholderService stakeholderService;
    private VehicleService vehicleService;
    private InsuranceService insuranceService;
    private Case caseA;
    private Case caseB;

    @BeforeEach
    void setUp() {
        cases = new InMemoryCaseRepository();
        persons = new InMemoryPersonRepository();
        vehicles = new InMemoryVehicleRepository();
        policies = new InMemoryInsurancePolicyRepository();
        access = new CaseAccessService(cases);
        caseService = new CaseRegistrationService(cases, event -> {}, access);
        stakeholderService = new StakeholderService(
                persons, new InMemoryCaseStakeholderRepository(), access,
                org.mockito.Mockito.mock(AuditService.class));
        vehicleService = new VehicleService(vehicles, persons, access);
        insuranceService = new InsuranceService(policies, vehicles, access);

        caseA = registerAs("alice", "A/2024", "PS-A");
        caseB = registerAs("bob", "B/2024", "PS-B");
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    private Case registerAs(String owner, String fir, String policeStation) {
        TestPrincipals.authenticate(owner, "IO");
        return cases.save(Case.register(
                FirIdentifier.of(fir, LocalDate.now(), policeStation, null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));
    }

    @Test
    void caseReadIsCrossCaseIsolated() {
        TestPrincipals.authenticate("alice", "IO");
        assertEquals(caseA.id(), caseService.getCase(caseA.id()).id());
        assertThrows(AuthorizationException.class, () -> caseService.getCase(caseB.id()));
    }

    @Test
    void oversightRoleReadsAnyCase() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertEquals(caseB.id(), caseService.getCase(caseB.id()).id());
    }

    @Test
    void vehicleIdIsScopedToParentCase() {
        TestPrincipals.authenticate("bob", "IO");
        var vehicle = vehicleService.addVehicle(
                caseB.id(), new VehicleDetails("B1234", true, null, null));

        TestPrincipals.authenticate("alice", "IO");
        assertThrows(ResourceNotFoundException.class,
                () -> vehicleService.getVehicle(caseA.id(), vehicle.id()));
        assertThrows(ResourceNotFoundException.class,
                () -> vehicleService.updateVehicle(
                        caseA.id(), vehicle.id(), new VehicleDetails("X", false, null, null)));

        TestPrincipals.authenticate("bob", "IO");
        assertEquals("X", vehicleService
                .updateVehicle(caseB.id(), vehicle.id(), new VehicleDetails("X", false, null, null))
                .registrationNumber().value());
    }

    @Test
    void personIdIsScopedToParentCase() {
        TestPrincipals.authenticate("bob", "IO");
        var person = persons.save(Person.record(
                caseB.id(), PersonName.of("Bob Person"), null, ContactInfo.empty(), null, null));

        TestPrincipals.authenticate("alice", "IO");
        assertThrows(ResourceNotFoundException.class, () -> stakeholderService.updatePerson(
                caseA.id(), person.id(),
                new PersonDetails("X", null, null, null, null, null)));
        assertThrows(ResourceNotFoundException.class,
                () -> stakeholderService.assignRole(caseA.id(), person.id(), "OWNER"));

        TestPrincipals.authenticate("bob", "IO");
        assertDoesNotThrow(() -> stakeholderService.updatePerson(
                caseB.id(), person.id(),
                new PersonDetails("Y", null, null, null, null, null)));
    }

    @Test
    void childPathToAnotherCaseIsDeniedNotLeaked() {
        TestPrincipals.authenticate("bob", "IO");
        var vehicle = vehicleService.addVehicle(
                caseB.id(), new VehicleDetails("B1234", true, null, null));

        // Alice addresses bob's case directly: the child check passes (it really is
        // in case B) but the case-level owner check must still deny with 403.
        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class,
                () -> vehicleService.getVehicle(caseB.id(), vehicle.id()));
    }

    @Test
    void policyIdIsScopedToParentCase() {
        TestPrincipals.authenticate("bob", "IO");
        var policy = insuranceService.addPolicy(
                caseB.id(), new PolicyDetails(null, "POL-B", null, null, null));

        TestPrincipals.authenticate("alice", "IO");
        assertThrows(ResourceNotFoundException.class,
                () -> insuranceService.getPolicy(caseA.id(), policy.id()));
        assertThrows(ResourceNotFoundException.class,
                () -> insuranceService.updatePolicy(
                        caseA.id(), policy.id(), new PolicyDetails(null, "POL-X", null, null, null)));
    }
}
