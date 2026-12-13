package com.tribunaltrack.caseregistry.domain.vo;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class ContactInfoTest {

    @Test
    void shouldCreateWithBoth() {
        var contact = ContactInfo.of("+91-9876543210", "user@example.com");
        assertEquals("+91-9876543210", contact.mobileNumber());
        assertEquals("user@example.com", contact.email());
        assertFalse(contact.isEmpty());
    }

    @Test
    void shouldCreateMobileOnly() {
        var contact = ContactInfo.ofMobile("9876543210");
        assertEquals("9876543210", contact.mobileNumber());
        assertNull(contact.email());
        assertFalse(contact.isEmpty());
    }

    @Test
    void shouldCreateEmpty() {
        var contact = ContactInfo.empty();
        assertNull(contact.mobileNumber());
        assertNull(contact.email());
        assertTrue(contact.isEmpty());
    }

    @Test
    void shouldRejectInvalidMobile() {
        assertThrows(ValidationException.class, () -> ContactInfo.of("123", null)); // too short
        assertThrows(ValidationException.class, () -> ContactInfo.of("abc", null)); // letters only
    }

    @Test
    void shouldRejectInvalidEmail() {
        assertThrows(ValidationException.class, () -> ContactInfo.of(null, "notanemail"));
        assertThrows(ValidationException.class, () -> ContactInfo.of(null, "@example.com"));
    }

    @Test
    void shouldEnforceValueEquality() {
        var c1 = ContactInfo.of("9876543210", "user@example.com");
        var c2 = ContactInfo.of("9876543210", "user@example.com");
        assertEquals(c1, c2);
        assertEquals(c1.hashCode(), c2.hashCode());
    }
}
