package com.tribunaltrack.caseregistry.domain.vo;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class NatureOfAccidentTest {

    @Test
    void shouldParseCaseInsensitive() {
        assertEquals(NatureOfAccident.INJURY, NatureOfAccident.from("injury"));
        assertEquals(NatureOfAccident.FATAL, NatureOfAccident.from("FATAL"));
        assertEquals(NatureOfAccident.PROPERTY_DAMAGE, NatureOfAccident.from("Property_Damage"));
    }

    @Test
    void shouldHaveLabels() {
        assertEquals("Injury", NatureOfAccident.INJURY.label());
        assertEquals("Damage/loss of property", NatureOfAccident.PROPERTY_DAMAGE.label());
    }

    @Test
    void shouldRejectInvalid() {
        assertThrows(ValidationException.class, () -> NatureOfAccident.from("UNKNOWN"));
    }
}
