package com.tribunaltrack.caseregistry.app;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.caseregistry.app.CaseCommands.AmendCase;
import com.tribunaltrack.caseregistry.app.CaseCommands.RegisterCase;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class CaseRegistrationServiceTest {

    private InMemoryCaseRepository caseRepository;
    private CaseRegistrationService service;

    @BeforeEach
    void setUp() {
        TestPrincipals.authenticate("tester", "IO");
        caseRepository = new InMemoryCaseRepository();
        service = new CaseRegistrationService(
                caseRepository, event -> {}, new CaseAccessService(caseRepository));
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    @Test
    void shouldRegisterNewCase() {
        var saved = service.register(new RegisterCase(
                "100/2024", LocalDate.of(2024, 1, 10), "City PS", "279 IPC",
                LocalDate.of(2024, 1, 5), LocalTime.of(14, 30),
                "NH48 Km 23", NatureOfAccident.INJURY));

        assertNotNull(saved.id());
        assertEquals("100/2024", saved.fir().firNumber());
        assertEquals(CaseStatus.REGISTERED, saved.status());
        assertEquals(1, service.listCases().size());
    }

    @Test
    void shouldRejectDuplicateFir() {
        service.register(new RegisterCase(
                "200/2024", null, "West PS", null,
                LocalDate.now(), null, null, null));

        assertThrows(ValidationException.class, () -> service.register(new RegisterCase(
                "200/2024", null, "West PS", null,
                LocalDate.now(), null, null, null)));
    }

    @Test
    void shouldGetCase() {
        var saved = service.register(new RegisterCase(
                "300/2024", null, "North PS", null, LocalDate.now(), null, null, null));

        var found = service.getCase(saved.id());
        assertEquals(saved, found);
    }

    @Test
    void shouldThrowOnMissingCase() {
        assertThrows(ResourceNotFoundException.class, () -> service.getCase(999L));
    }

    @Test
    void shouldAmendCase() {
        var saved = service.register(new RegisterCase(
                "400/2024", null, "East PS", "279",
                LocalDate.of(2024, 2, 1), null, null, null));

        var amended = service.amend(saved.id(), new AmendCase(
                "304A", LocalDate.of(2024, 2, 10),
                LocalTime.of(10, 0), "New Place", NatureOfAccident.FATAL));

        assertEquals("304A", amended.fir().section());
        assertEquals(LocalDate.of(2024, 2, 10), amended.accidentDate());
        assertEquals("New Place", amended.accidentPlace());
        assertEquals(NatureOfAccident.FATAL, amended.natureOfAccident());
    }

    @Test
    void shouldAmendWithoutSectionChange() {
        var saved = service.register(new RegisterCase(
                "500/2024", null, "South PS", "279",
                LocalDate.now(), null, null, null));

        var amended = service.amend(saved.id(), new AmendCase(
                null, LocalDate.now(), null, null, null));

        assertEquals("279", amended.fir().section()); // unchanged
    }

    @Test
    void shouldNotExposeDirectStatusMutation() {
        // Regression guard for TT-CRIT-001: case lifecycle status must only change
        // through WorkflowTransitionService, never the registration service.
        assertTrue(
                Arrays.stream(CaseRegistrationService.class.getMethods())
                        .noneMatch(method -> method.getName().equals("changeStatus")),
                "CaseRegistrationService must not expose direct status mutation");
    }
}
