package com.tribunaltrack.caseregistry.domain.vo;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class RegistrationNumberTest {

    @Test
    void shouldAcceptAlphanumeric() {
        var reg = RegistrationNumber.of("DL01AB1234");
        assertEquals("DL01AB1234", reg.value());
    }

    @Test
    void shouldUppercaseAndStripSeparators() {
        var reg = RegistrationNumber.of("dl-01-ab-1234");
        assertEquals("DL01AB1234", reg.value());

        reg = RegistrationNumber.of("mh 02 xy 5678");
        assertEquals("MH02XY5678", reg.value());
    }

    @Test
    void shouldRejectSpecialCharacters() {
        assertThrows(ValidationException.class, () -> RegistrationNumber.of("DL@01#1234"));
    }

    @Test
    void shouldRejectOver20Chars() {
        assertThrows(ValidationException.class,
                () -> RegistrationNumber.of("VERYLONGREGISTRATIONNUMBER123"));
    }

    @Test
    void shouldEnforceValueEquality() {
        var r1 = RegistrationNumber.of("DL-01-AB-1234");
        var r2 = RegistrationNumber.of("dl01ab1234");
        assertEquals(r1, r2);
        assertEquals(r1.hashCode(), r2.hashCode());
    }
}
