package com.tribunaltrack.investigation.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.model.Vehicle;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.repository.VehicleRepository;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.investigation.app.InvestigationCommands.AccidentDetails;
import com.tribunaltrack.investigation.app.InvestigationCommands.MechanicalDetails;
import com.tribunaltrack.investigation.app.InvestigationCommands.SitePlanDetails;
import com.tribunaltrack.investigation.app.InvestigationCommands.TreatmentDetails;
import com.tribunaltrack.investigation.app.InvestigationCommands.VerificationDetails;
import com.tribunaltrack.investigation.domain.model.AccidentDetail;
import com.tribunaltrack.investigation.domain.model.SitePlan;
import com.tribunaltrack.investigation.domain.repository.InvestigationRepositories.AccidentDetailRepository;
import com.tribunaltrack.investigation.domain.repository.InvestigationRepositories.HospitalRepository;
import com.tribunaltrack.investigation.domain.repository.InvestigationRepositories.MechanicalInspectionRepository;
import com.tribunaltrack.investigation.domain.repository.InvestigationRepositories.SitePlanRepository;
import com.tribunaltrack.investigation.domain.repository.InvestigationRepositories.TreatmentRecordRepository;
import com.tribunaltrack.investigation.domain.repository.InvestigationRepositories.VerificationReportRepository;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Record-scoped access tests for the Investigation context (TT-CRIT-002).
 * Every case-specific read/write must authorize through {@link CaseAccessService},
 * and a mismatched path case id versus a referenced resource's owning case must
 * be rejected without persisting.
 */
class InvestigationCaseScopeTest {

    private final InMemoryCaseRepository cases = new InMemoryCaseRepository();
    private AccidentDetailRepository accidents;
    private SitePlanRepository sitePlans;
    private MechanicalInspectionRepository inspections;
    private TreatmentRecordRepository treatments;
    private VerificationReportRepository verifications;
    private VehicleRepository vehicles;
    private PersonRepository persons;
    private Case caseA;
    private Case caseB;
    private AccidentDetailService accidentService;
    private SitePlanService sitePlanService;
    private MechanicalInspectionService inspectionService;
    private TreatmentService treatmentService;
    private VerificationService verificationService;

    @BeforeEach
    void setUp() {
        TestPrincipals.authenticate("alice", "IO");
        caseA = cases.save(Case.register(
                FirIdentifier.of("A/2024", LocalDate.now(), "PS-A", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));

        TestPrincipals.authenticate("bob", "IO");
        caseB = cases.save(Case.register(
                FirIdentifier.of("B/2024", LocalDate.now(), "PS-B", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY));

        CaseAccessService access = new CaseAccessService(cases);
        accidents = mock(AccidentDetailRepository.class);
        sitePlans = mock(SitePlanRepository.class);
        inspections = mock(MechanicalInspectionRepository.class);
        treatments = mock(TreatmentRecordRepository.class);
        verifications = mock(VerificationReportRepository.class);
        vehicles = mock(VehicleRepository.class);
        persons = mock(PersonRepository.class);

        when(accidents.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(sitePlans.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(inspections.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(treatments.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(verifications.save(any())).thenAnswer(inv -> inv.getArgument(0));

        accidentService = new AccidentDetailService(access, accidents);
        sitePlanService = new SitePlanService(access, sitePlans);
        inspectionService = new MechanicalInspectionService(access, vehicles, inspections);
        treatmentService = new TreatmentService(access, persons, mock(HospitalRepository.class), treatments);
        verificationService = new VerificationService(access, vehicles, verifications);
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    @Test
    void ownerReadsOwnCaseRecords() {
        AccidentDetail accidentOfB = AccidentDetail.record(
                caseB.id(), "Severe", null, null, null, null, null, null, null, null, null, null, null);
        SitePlan sitePlanOfB = mock(SitePlan.class);
        when(accidents.findAccidentByCaseId(caseB.id())).thenReturn(Optional.of(accidentOfB));
        when(sitePlans.findSitePlanByCaseId(caseB.id())).thenReturn(Optional.of(sitePlanOfB));

        TestPrincipals.authenticate("bob", "IO");
        assertEquals(accidentOfB, accidentService.get(caseB.id()));
        assertEquals(sitePlanOfB, sitePlanService.get(caseB.id()));
    }

    @Test
    void crossCaseReadsAreDenied() {
        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class, () -> accidentService.get(caseB.id()));
        assertThrows(AuthorizationException.class, () -> sitePlanService.get(caseB.id()));
        assertThrows(AuthorizationException.class, () -> inspectionService.list(caseB.id()));
        assertThrows(AuthorizationException.class, () -> treatmentService.list(caseB.id()));
        assertThrows(AuthorizationException.class, () -> verificationService.list(caseB.id()));
    }

    @Test
    void oversightRoleReadsForeignCase() {
        when(accidents.findAccidentByCaseId(caseB.id())).thenReturn(Optional.of(
                AccidentDetail.record(caseB.id(), null, null, null, null, null, null, null, null, null, null, null, null)));
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertNotNull(accidentService.get(caseB.id()));
    }

    @Test
    void crossCaseWritesAreDeniedAndPersistNothing() {
        TestPrincipals.authenticate("alice", "IO");

        assertThrows(AuthorizationException.class,
                () -> accidentService.save(caseB.id(), mock(AccidentDetails.class)));
        assertThrows(AuthorizationException.class,
                () -> sitePlanService.save(caseB.id(), mock(SitePlanDetails.class)));
        assertThrows(AuthorizationException.class,
                () -> inspectionService.create(caseB.id(), mock(MechanicalDetails.class)));
        assertThrows(AuthorizationException.class,
                () -> treatmentService.create(caseB.id(), mock(TreatmentDetails.class)));
        assertThrows(AuthorizationException.class,
                () -> verificationService.create(caseB.id(), mock(VerificationDetails.class)));

        verify(accidents, never()).save(any());
        verify(sitePlans, never()).save(any());
        verify(inspections, never()).save(any());
        verify(treatments, never()).save(any());
        verify(verifications, never()).save(any());
    }

    @Test
    void mismatchedVehicleFromAnotherCaseIsRejected() {
        Vehicle vehicleOfB = mock(Vehicle.class);
        when(vehicleOfB.caseId()).thenReturn(caseB.id());
        when(vehicles.findById(55L)).thenReturn(Optional.of(vehicleOfB));

        TestPrincipals.authenticate("alice", "IO");
        MechanicalDetails details = new MechanicalDetails(
                55L, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);

        assertThrows(ValidationException.class, () -> inspectionService.create(caseA.id(), details));
        verify(inspections, never()).save(any());
    }

    @Test
    void mismatchedPersonFromAnotherCaseIsRejected() {
        Person personOfB = mock(Person.class);
        when(personOfB.caseId()).thenReturn(caseB.id());
        when(persons.findById(77L)).thenReturn(Optional.of(personOfB));

        TestPrincipals.authenticate("alice", "IO");
        TreatmentDetails details = new TreatmentDetails(
                77L, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null);

        assertThrows(ValidationException.class, () -> treatmentService.create(caseA.id(), details));
        verify(treatments, never()).save(any());
    }

    @Test
    void unknownCaseIsNotFound() {
        TestPrincipals.authenticate("bob", "IO");
        assertThrows(ResourceNotFoundException.class, () -> accidentService.get(999L));
        assertThrows(ResourceNotFoundException.class, () -> sitePlanService.get(999L));
    }

    @Test
    void ownerCanCaptureInspectionOnOwnCase() {
        Vehicle vehicleOfB = mock(Vehicle.class);
        when(vehicleOfB.caseId()).thenReturn(caseB.id());
        when(vehicles.findById(55L)).thenReturn(Optional.of(vehicleOfB));

        TestPrincipals.authenticate("bob", "IO");
        MechanicalDetails details = new MechanicalDetails(
                55L, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);

        assertNotNull(inspectionService.create(caseB.id(), details));
        verify(inspections).save(any());
    }
}
