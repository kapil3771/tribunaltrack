package com.tribunaltrack.caseregistry.domain.model;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.caseregistry.domain.vo.*;
import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class PersonTest {

    @Test
    void shouldRecordNewPerson() {
        var person = Person.record(
                1L,
                PersonName.of("John Doe"),
                Address.of("123 Street"),
                ContactInfo.ofMobile("9876543210"),
                AadhaarRef.of("234567890123"),
                PanRef.of("ABCDE1234F"));

        assertNull(person.id());
        assertEquals(1L, person.caseId());
        assertEquals("John Doe", person.name().value());
        assertEquals("123 Street", person.address().value());
        assertEquals("9876543210", person.contactInfo().mobileNumber());
        assertEquals("234567890123", person.aadhaar().value());
        assertEquals("ABCDE1234F", person.pan().value());
    }

    @Test
    void shouldRecordPersonWithNullOptionalFields() {
        var person = Person.record(2L, PersonName.of("Jane Doe"), null, ContactInfo.empty(), null, null);

        assertNull(person.address());
        assertTrue(person.contactInfo().isEmpty());
        assertNull(person.aadhaar());
        assertNull(person.pan());
    }

    @Test
    void shouldRejectRecordWithoutCaseId() {
        assertThrows(ValidationException.class,
                () -> Person.record(null, PersonName.of("Test"), null, ContactInfo.empty(), null, null));
    }

    @Test
    void shouldRehydrateExistingPerson() {
        var person = Person.rehydrate(
                10L, 5L, PersonName.of("Alice"), null, ContactInfo.empty(), null, null);

        assertEquals(10L, person.id());
        assertEquals(5L, person.caseId());
    }

    @Test
    void shouldRejectRehydrateWithoutId() {
        assertThrows(ValidationException.class,
                () -> Person.rehydrate(null, 1L, PersonName.of("Bob"), null, ContactInfo.empty(), null, null));
    }

    @Test
    void shouldUpdateDetails() {
        var person = Person.record(3L, PersonName.of("Old Name"), null, ContactInfo.empty(), null, null);

        person.updateDetails(
                PersonName.of("New Name"),
                Address.of("New Address"),
                ContactInfo.of("1234567890", "new@example.com"),
                AadhaarRef.of("298765432109"),
                PanRef.of("XYZAB9876C"));

        assertEquals("New Name", person.name().value());
        assertEquals("New Address", person.address().value());
        assertEquals("1234567890", person.contactInfo().mobileNumber());
        assertEquals("new@example.com", person.contactInfo().email());
        assertEquals("298765432109", person.aadhaar().value());
        assertEquals("XYZAB9876C", person.pan().value());
    }

    @Test
    void shouldEnforceIdEquality() {
        var p1 = Person.rehydrate(50L, 1L, PersonName.of("A"), null, ContactInfo.empty(), null, null);
        var p2 = Person.rehydrate(50L, 2L, PersonName.of("B"), null, ContactInfo.empty(), null, null);
        var p3 = Person.rehydrate(51L, 1L, PersonName.of("A"), null, ContactInfo.empty(), null, null);

        assertEquals(p1, p2); // same id
        assertNotEquals(p1, p3); // different id
        assertEquals(p1.hashCode(), p2.hashCode());
    }
}
