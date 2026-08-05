package com.tribunaltrack.caseregistry.domain.vo;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.shared.exception.ValidationException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class FirIdentifierTest {

    @Test
    void shouldCreateWithMandatoryFields() {
        var fir = FirIdentifier.of("123/2024", LocalDate.of(2024, 3, 15), "City Police", null);
        assertEquals("123/2024", fir.firNumber());
        assertEquals("City Police", fir.policeStation());
        assertEquals(LocalDate.of(2024, 3, 15), fir.firDate());
        assertNull(fir.section());
    }

    @Test
    void shouldCreateWithAllFields() {
        var fir = FirIdentifier.of("456/2024", LocalDate.of(2024, 5, 1), "Highway PS", "279 IPC");
        assertEquals("456/2024", fir.firNumber());
        assertEquals("Highway PS", fir.policeStation());
        assertEquals(LocalDate.of(2024, 5, 1), fir.firDate());
        assertEquals("279 IPC", fir.section());
    }

    @Test
    void shouldRejectBlankFirNumber() {
        assertThrows(ValidationException.class,
                () -> FirIdentifier.of("", LocalDate.now(), "PS", null));
    }

    @Test
    void shouldRejectBlankPoliceStation() {
        assertThrows(ValidationException.class,
                () -> FirIdentifier.of("123/2024", LocalDate.now(), "  ", null));
    }

    @Test
    void shouldEnforceEqualityOnNaturalKey() {
        var fir1 = FirIdentifier.of("100/2024", LocalDate.of(2024, 1, 1), "North PS", "279");
        var fir2 = FirIdentifier.of("100/2024", LocalDate.of(2024, 1, 2), "North PS", "304A");
        var fir3 = FirIdentifier.of("100/2024", LocalDate.of(2024, 1, 1), "South PS", "279");

        assertEquals(fir1, fir2); // same number+station, different date/section
        assertNotEquals(fir1, fir3); // different station
        assertEquals(fir1.hashCode(), fir2.hashCode());
    }
}
