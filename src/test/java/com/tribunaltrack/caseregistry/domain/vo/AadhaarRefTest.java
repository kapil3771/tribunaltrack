package com.tribunaltrack.caseregistry.domain.vo;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class AadhaarRefTest {

    @Test
    void shouldAcceptValid12Digit() {
        var aadhaar = AadhaarRef.of("234567890123");
        assertEquals("234567890123", aadhaar.value());
    }

    @Test
    void shouldStripSpacesAndHyphens() {
        var aadhaar = AadhaarRef.of("2345-6789-0123");
        assertEquals("234567890123", aadhaar.value());

        aadhaar = AadhaarRef.of("2345 6789 0123");
        assertEquals("234567890123", aadhaar.value());
    }

    @Test
    void shouldRejectStartingWithZeroOrOne() {
        assertThrows(ValidationException.class, () -> AadhaarRef.of("023456789012"));
        assertThrows(ValidationException.class, () -> AadhaarRef.of("123456789012"));
    }

    @Test
    void shouldRejectNon12Digit() {
        assertThrows(ValidationException.class, () -> AadhaarRef.of("23456789012")); // 11
        assertThrows(ValidationException.class, () -> AadhaarRef.of("2345678901234")); // 13
    }

    @Test
    void shouldMaskAllButLast4() {
        var aadhaar = AadhaarRef.of("234567890123");
        assertEquals("XXXX-XXXX-0123", aadhaar.masked());
        assertEquals("XXXX-XXXX-0123", aadhaar.toString());
    }

    @Test
    void shouldEnforceValueEquality() {
        var a1 = AadhaarRef.of("2345 6789 0123");
        var a2 = AadhaarRef.of("234567890123");
        assertEquals(a1, a2);
        assertEquals(a1.hashCode(), a2.hashCode());
    }
}
