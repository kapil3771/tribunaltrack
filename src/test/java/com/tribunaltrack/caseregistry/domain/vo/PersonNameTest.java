package com.tribunaltrack.caseregistry.domain.vo;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class PersonNameTest {

    @Test
    void shouldAcceptValidName() {
        var name = PersonName.of("Rajesh Kumar");
        assertEquals("Rajesh Kumar", name.value());
    }

    @Test
    void shouldRejectBlank() {
        assertThrows(ValidationException.class, () -> PersonName.of(""));
        assertThrows(ValidationException.class, () -> PersonName.of("   "));
    }

    @Test
    void shouldRejectOver150Chars() {
        String longName = "A".repeat(151);
        assertThrows(ValidationException.class, () -> PersonName.of(longName));
    }

    @Test
    void shouldEnforceValueEquality() {
        var n1 = PersonName.of("John Doe");
        var n2 = PersonName.of("John Doe");
        assertEquals(n1, n2);
        assertEquals(n1.hashCode(), n2.hashCode());
    }
}
