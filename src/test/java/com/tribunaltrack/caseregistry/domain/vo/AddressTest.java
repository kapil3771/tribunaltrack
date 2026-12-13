package com.tribunaltrack.caseregistry.domain.vo;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class AddressTest {

    @Test
    void shouldAcceptValidAddress() {
        var addr = Address.of("123 Main St, Delhi 110001");
        assertEquals("123 Main St, Delhi 110001", addr.value());
    }

    @Test
    void shouldReturnNullForBlank() {
        assertNull(Address.of(""));
        assertNull(Address.of("   "));
    }

    @Test
    void shouldRejectOver500Chars() {
        String longAddr = "A".repeat(501);
        assertThrows(ValidationException.class, () -> Address.of(longAddr));
    }

    @Test
    void shouldEnforceValueEquality() {
        var a1 = Address.of("Same Street");
        var a2 = Address.of("Same Street");
        assertEquals(a1, a2);
        assertEquals(a1.hashCode(), a2.hashCode());
    }
}
