package com.tribunaltrack.caseregistry.api.dto;

import com.tribunaltrack.caseregistry.domain.model.Person;

/**
 * Person projection returned to clients. Identity documents are masked (Aadhaar)
 * or emitted verbatim (PAN) via the value objects' own accessors; null when absent.
 */
public record PersonResponse(
        Long id,
        Long caseId,
        String name,
        String address,
        String mobile,
        String email,
        String aadhaarMasked,
        String pan) {

    public static PersonResponse from(Person person) {
        return new PersonResponse(
                person.id(),
                person.caseId(),
                person.name().value(),
                person.address() == null ? null : person.address().value(),
                person.contactInfo() == null ? null : person.contactInfo().mobileNumber(),
                person.contactInfo() == null ? null : person.contactInfo().email(),
                person.aadhaar() == null ? null : person.aadhaar().masked(),
                person.pan() == null ? null : person.pan().value());
    }
}
