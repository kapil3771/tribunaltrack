package com.tribunaltrack.caseregistry.app;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.caseregistry.app.CaseCommands.PersonDetails;
import com.tribunaltrack.caseregistry.app.CaseCommands.RegisterCase;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseStakeholderRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryPersonRepository;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StakeholderServiceTest {

    private InMemoryCaseRepository caseRepository;
    private InMemoryPersonRepository personRepository;
    private InMemoryCaseStakeholderRepository stakeholderRepository;
    private CaseRegistrationService caseService;
    private StakeholderService stakeholderService;

    @BeforeEach
    void setUp() {
        caseRepository = new InMemoryCaseRepository();
        personRepository = new InMemoryPersonRepository();
        stakeholderRepository = new InMemoryCaseStakeholderRepository();
        caseService = new CaseRegistrationService(caseRepository, event -> {});
        stakeholderService = new StakeholderService(caseRepository, personRepository, stakeholderRepository);
    }

    private Long createCase() {
        return caseService.register(new RegisterCase(
                "FIR-1", null, "PS", null, LocalDate.now(), null, null, NatureOfAccident.INJURY)).id();
    }

    @Test
    void shouldAddStakeholder() {
        Long caseId = createCase();

        var person = stakeholderService.addStakeholder(caseId, "DRIVER", new PersonDetails(
                "John Doe", null, "9876543210", null, null, null));

        assertNotNull(person.id());
        assertEquals(caseId, person.caseId());
        assertEquals("John Doe", person.name().value());
        assertEquals(1, stakeholderService.listStakeholders(caseId).size());
    }

    @Test
    void shouldRejectStakeholderForMissingCase() {
        assertThrows(ResourceNotFoundException.class, () ->
                stakeholderService.addStakeholder(999L, "DRIVER", new PersonDetails(
                        "Name", null, null, null, null, null)));
    }

    @Test
    void shouldListPersons() {
        Long caseId = createCase();
        stakeholderService.addStakeholder(caseId, "DRIVER", new PersonDetails(
                "Alice", null, null, null, null, null));
        stakeholderService.addStakeholder(caseId, "VICTIM", new PersonDetails(
                "Bob", null, null, null, null, null));

        assertEquals(2, stakeholderService.listPersons(caseId).size());
    }

    @Test
    void shouldUpdatePerson() {
        Long caseId = createCase();
        var person = stakeholderService.addStakeholder(caseId, "WITNESS", new PersonDetails(
                "Old Name", null, null, null, null, null));

        var updated = stakeholderService.updatePerson(person.id(), new PersonDetails(
                "New Name", "New Address", "1234567890", "x@y.com", null, null));

        assertEquals("New Name", updated.name().value());
        assertEquals("New Address", updated.address().value());
        assertEquals("1234567890", updated.contactInfo().mobileNumber());
        assertEquals("x@y.com", updated.contactInfo().email());
    }

    @Test
    void shouldAssignAdditionalRole() {
        Long caseId = createCase();
        var person = stakeholderService.addStakeholder(caseId, "DRIVER", new PersonDetails(
                "Charlie", null, null, null, null, null));

        var link = stakeholderService.assignRole(person.id(), "OWNER");

        assertEquals(person.id(), link.personId());
        assertEquals(caseId, link.caseId());
        assertEquals(2, stakeholderService.listStakeholders(caseId).size());
    }

    @Test
    void shouldRejectDuplicateRoleAssignment() {
        Long caseId = createCase();
        var person = stakeholderService.addStakeholder(caseId, "DRIVER", new PersonDetails(
                "Dave", null, null, null, null, null));

        assertThrows(ValidationException.class, () ->
                stakeholderService.assignRole(person.id(), "DRIVER"));
    }

    @Test
    void shouldRemoveRole() {
        Long caseId = createCase();
        var person = stakeholderService.addStakeholder(caseId, "WITNESS", new PersonDetails(
                "Eve", null, null, null, null, null));

        stakeholderService.removeRole(caseId, person.id(), "WITNESS");

        assertEquals(0, stakeholderService.listStakeholders(caseId).size());
        // Person still exists
        assertEquals(1, stakeholderService.listPersons(caseId).size());
    }

    @Test
    void shouldRejectRemoveMissingRole() {
        Long caseId = createCase();
        var person = stakeholderService.addStakeholder(caseId, "INFORMANT", new PersonDetails(
                "Frank", null, null, null, null, null));

        assertThrows(ResourceNotFoundException.class, () ->
                stakeholderService.removeRole(caseId, person.id(), "DRIVER"));
    }
}
