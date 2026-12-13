package com.tribunaltrack.caseregistry.app;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.caseregistry.app.CaseCommands.RegisterCase;
import com.tribunaltrack.caseregistry.app.CaseCommands.VehicleDetails;
import com.tribunaltrack.caseregistry.app.support.*;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.vo.ContactInfo;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VehicleServiceTest {

    private InMemoryCaseRepository caseRepository;
    private InMemoryPersonRepository personRepository;
    private InMemoryVehicleRepository vehicleRepository;
    private VehicleService vehicleService;
    private Long caseId;

    @BeforeEach
    void setUp() {
        TestPrincipals.authenticate("tester", "IO");
        caseRepository = new InMemoryCaseRepository();
        personRepository = new InMemoryPersonRepository();
        vehicleRepository = new InMemoryVehicleRepository();
        var caseAccess = new CaseAccessService(caseRepository);
        var caseService = new CaseRegistrationService(caseRepository, event -> {}, caseAccess);
        vehicleService = new VehicleService(vehicleRepository, personRepository, caseAccess);

        caseId = caseService.register(new RegisterCase(
                "FIR-V1", null, "PS", null, LocalDate.now(), null, null, NatureOfAccident.INJURY)).id();
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    @Test
    void shouldAddVehicle() {
        var vehicle = vehicleService.addVehicle(caseId, new VehicleDetails(
                "DL01AB1234", true, null, null));

        assertNotNull(vehicle.id());
        assertEquals(caseId, vehicle.caseId());
        assertEquals("DL01AB1234", vehicle.registrationNumber().value());
        assertTrue(vehicle.isOffending());
    }

    @Test
    void shouldAddVehicleWithDriverInSameCase() {
        var driver = personRepository.save(Person.record(
                caseId, PersonName.of("Driver"), null, ContactInfo.empty(), null, null));

        var vehicle = vehicleService.addVehicle(caseId, new VehicleDetails(
                null, false, driver.id(), null));

        assertEquals(driver.id(), vehicle.driverPersonId());
    }

    @Test
    void shouldRejectDuplicateRegistrationInCase() {
        vehicleService.addVehicle(caseId, new VehicleDetails("MH02XY5678", false, null, null));

        assertThrows(ValidationException.class, () ->
                vehicleService.addVehicle(caseId, new VehicleDetails("MH02XY5678", true, null, null)));
    }

    @Test
    void shouldRejectDriverOutsideCase() {
        // A person belonging to a different case must not be bound as this case's driver.
        Case otherCase = caseRepository.save(Case.register(
                FirIdentifier.of("OTHER", null, "Other PS", null),
                LocalDate.now(), null, null, null));
        Person outsider = personRepository.save(Person.record(
                otherCase.id(), PersonName.of("Outsider"), null, ContactInfo.empty(), null, null));

        assertThrows(ValidationException.class, () ->
                vehicleService.addVehicle(caseId, new VehicleDetails(
                        null, false, outsider.id(), null)));
    }

    @Test
    void shouldListVehicles() {
        vehicleService.addVehicle(caseId, new VehicleDetails("A", false, null, null));
        vehicleService.addVehicle(caseId, new VehicleDetails("B", false, null, null));

        assertEquals(2, vehicleService.listVehicles(caseId).size());
    }

    @Test
    void shouldUpdateVehicle() {
        var vehicle = vehicleService.addVehicle(caseId, new VehicleDetails("OLD", false, null, null));

        var updated = vehicleService.updateVehicle(caseId, vehicle.id(), new VehicleDetails(
                "NEW", true, null, null));

        assertEquals("NEW", updated.registrationNumber().value());
        assertTrue(updated.isOffending());
    }

    @Test
    void shouldThrowOnMissingVehicle() {
        assertThrows(ResourceNotFoundException.class, () -> vehicleService.getVehicle(caseId, 999L));
    }
}
