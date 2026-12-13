package com.tribunaltrack.caseregistry.domain.vo;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class PanRefTest {

    @Test
    void shouldAcceptValidPan() {
        var pan = PanRef.of("ABCDE1234F");
        assertEquals("ABCDE1234F", pan.value());
    }

    @Test
    void shouldUppercaseInput() {
        var pan = PanRef.of("abcde1234f");
        assertEquals("ABCDE1234F", pan.value());
    }

    @Test
    void shouldRejectInvalidFormat() {
        assertThrows(ValidationException.class, () -> PanRef.of("ABC1234567")); // wrong pattern
        assertThrows(ValidationException.class, () -> PanRef.of("ABCDE12345")); // too long
        assertThrows(ValidationException.class, () -> PanRef.of("12345ABCDE")); // wrong order
    }

    @Test
    void shouldEnforceValueEquality() {
        var p1 = PanRef.of("ABCDE1234F");
        var p2 = PanRef.of("abcde1234f");
        assertEquals(p1, p2);
        assertEquals(p1.hashCode(), p2.hashCode());
    }
}
