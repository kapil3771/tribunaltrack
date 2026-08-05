package com.tribunaltrack.caseregistry.domain.model;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class CaseTest {

    @Test
    void shouldRegisterNewCase() {
        var fir = FirIdentifier.of("100/2024", LocalDate.of(2024, 2, 1), "City PS", "279 IPC");
        var caseEntity = Case.register(
                fir,
                LocalDate.of(2024, 1, 30),
                LocalTime.of(14, 30),
                "NH48 Km 23",
                NatureOfAccident.INJURY);

        assertNull(caseEntity.id());
        assertEquals(fir, caseEntity.fir());
        assertEquals(LocalDate.of(2024, 1, 30), caseEntity.accidentDate());
        assertEquals(LocalTime.of(14, 30), caseEntity.accidentTime());
        assertEquals("NH48 Km 23", caseEntity.accidentPlace());
        assertEquals(NatureOfAccident.INJURY, caseEntity.natureOfAccident());
        assertEquals(CaseStatus.REGISTERED, caseEntity.status());
    }

    @Test
    void shouldRejectRegisterWithoutAccidentDate() {
        var fir = FirIdentifier.of("100/2024", LocalDate.now(), "PS", null);
        assertThrows(ValidationException.class, () -> Case.register(fir, null, null, null, null));
    }

    @Test
    void shouldRehydrateExistingCase() {
        var fir = FirIdentifier.of("200/2024", LocalDate.of(2024, 3, 1), "West PS", "304A IPC");
        var caseEntity = Case.rehydrate(
                42L, fir, LocalDate.of(2024, 2, 28), null, "Location X", NatureOfAccident.FATAL, CaseStatus.REGISTERED);

        assertEquals(42L, caseEntity.id());
        assertEquals(fir, caseEntity.fir());
        assertEquals(CaseStatus.REGISTERED, caseEntity.status());
    }

    @Test
    void shouldRejectRehydrateWithoutId() {
        var fir = FirIdentifier.of("300/2024", LocalDate.now(), "PS", null);
        assertThrows(ValidationException.class,
                () -> Case.rehydrate(null, fir, LocalDate.now(), null, null, null, CaseStatus.DRAFT));
    }

    @Test
    void shouldAmendAccidentParticulars() {
        var fir = FirIdentifier.of("400/2024", LocalDate.now(), "PS", null);
        var caseEntity = Case.register(fir, LocalDate.of(2024, 4, 1), null, null, null);

        caseEntity.amendAccidentParticulars(
                LocalDate.of(2024, 4, 2), LocalTime.of(10, 15), "New Location", NatureOfAccident.PROPERTY_DAMAGE);

        assertEquals(LocalDate.of(2024, 4, 2), caseEntity.accidentDate());
        assertEquals(LocalTime.of(10, 15), caseEntity.accidentTime());
        assertEquals("New Location", caseEntity.accidentPlace());
        assertEquals(NatureOfAccident.PROPERTY_DAMAGE, caseEntity.natureOfAccident());
    }

    @Test
    void shouldAmendFirSection() {
        var fir = FirIdentifier.of("500/2024", LocalDate.now(), "PS", "279");
        var caseEntity = Case.register(fir, LocalDate.now(), null, null, null);

        caseEntity.amendFirSection("304A IPC");

        assertEquals("304A IPC", caseEntity.fir().section());
    }

    @Test
    void shouldChangeStatus() {
        var fir = FirIdentifier.of("600/2024", LocalDate.now(), "PS", null);
        var caseEntity = Case.rehydrate(10L, fir, LocalDate.now(), null, null, null, CaseStatus.DRAFT);

        caseEntity.changeStatus(CaseStatus.REGISTERED);

        assertEquals(CaseStatus.REGISTERED, caseEntity.status());
    }

    @Test
    void shouldEnforceIdEquality() {
        var fir1 = FirIdentifier.of("700/2024", LocalDate.now(), "PS", null);
        var fir2 = FirIdentifier.of("800/2024", LocalDate.now(), "PS", null);

        var c1 = Case.rehydrate(99L, fir1, LocalDate.now(), null, null, null, CaseStatus.DRAFT);
        var c2 = Case.rehydrate(99L, fir2, LocalDate.now(), null, null, null, CaseStatus.REGISTERED);
        var c3 = Case.rehydrate(100L, fir1, LocalDate.now(), null, null, null, CaseStatus.DRAFT);

        assertEquals(c1, c2); // same id, different FIR
        assertNotEquals(c1, c3); // different id
        assertEquals(c1.hashCode(), c2.hashCode());
    }
}
