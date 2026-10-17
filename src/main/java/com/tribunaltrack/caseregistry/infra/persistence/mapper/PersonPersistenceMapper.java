package com.tribunaltrack.caseregistry.infra.persistence.mapper;

import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.vo.AadhaarRef;
import com.tribunaltrack.caseregistry.domain.vo.Address;
import com.tribunaltrack.caseregistry.domain.vo.ContactInfo;
import com.tribunaltrack.caseregistry.domain.vo.PanRef;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.caseregistry.infra.persistence.PersonJpaEntity;

/**
 * Maps between the {@link Person} entity and its {@link PersonJpaEntity} row.
 * Contact/address/identity value objects are flattened to columns and re-parsed on
 * rehydration so their invariants are re-asserted.
 */
public final class PersonPersistenceMapper {

    private PersonPersistenceMapper() {
    }

    public static Person toDomain(PersonJpaEntity entity) {
        Address address = Address.of(entity.getAddress());
        ContactInfo contact = ContactInfo.of(entity.getMobileNumber(), entity.getEmail());
        AadhaarRef aadhaar =
                entity.getAadhaarNumber() == null ? null : AadhaarRef.of(entity.getAadhaarNumber());
        PanRef pan = entity.getPanNumber() == null ? null : PanRef.of(entity.getPanNumber());
        return Person.rehydrate(
                entity.getId(),
                entity.getCaseId(),
                PersonName.of(entity.getFullName()),
                address,
                contact,
                aadhaar,
                pan,
                entity.getVerificationStatus() == null
                        ? VerificationStatus.UNVERIFIED
                        : VerificationStatus.valueOf(entity.getVerificationStatus()),
                entity.getVerifiedAt(),
                entity.getVerifiedBy());
    }

    public static PersonJpaEntity toNewEntity(Person person) {
        PersonJpaEntity entity = new PersonJpaEntity();
        applyToEntity(person, entity);
        return entity;
    }

    /** Copies mutable state from a domain person onto an already-managed entity. */
    public static void applyToEntity(Person person, PersonJpaEntity entity) {
        entity.setCaseId(person.caseId());
        entity.setFullName(person.name().value());
        entity.setAddress(person.address() == null ? null : person.address().value());
        ContactInfo contact = person.contactInfo();
        entity.setMobileNumber(contact == null ? null : contact.mobileNumber());
        entity.setEmail(contact == null ? null : contact.email());
        entity.setAadhaarNumber(person.aadhaar() == null ? null : person.aadhaar().value());
        entity.setPanNumber(person.pan() == null ? null : person.pan().value());
        entity.setVerificationStatus(person.verificationStatus().name());
        entity.setVerifiedAt(person.verifiedAt());
        entity.setVerifiedBy(person.verifiedBy());
    }
}
