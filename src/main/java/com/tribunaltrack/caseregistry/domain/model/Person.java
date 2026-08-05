package com.tribunaltrack.caseregistry.domain.model;

import com.tribunaltrack.caseregistry.domain.vo.AadhaarRef;
import com.tribunaltrack.caseregistry.domain.vo.Address;
import com.tribunaltrack.caseregistry.domain.vo.ContactInfo;
import com.tribunaltrack.caseregistry.domain.vo.PanRef;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;

/**
 * Person entity (Blueprint §2 {@code Party}/{@code Person}; §4 {@code persons}
 * table, M:1 case, base of party specializations). A person is captured within a
 * case's boundary and linked to the case through one or more
 * {@link CaseStakeholder} roles (DD Driver/Owner/Victim/… domains).
 *
 * <p>Framework-free. The stakeholder <em>role</em> is not a property of the person
 * — it lives on the {@code case_stakeholders} junction so a person may hold
 * several roles (e.g. owner-cum-driver) on the same case.
 */
public final class Person {

    private final Long id;
    private final Long caseId;
    private PersonName name;
    private Address address;
    private ContactInfo contactInfo;
    private AadhaarRef aadhaar;
    private PanRef pan;

    private Person(
            Long id,
            Long caseId,
            PersonName name,
            Address address,
            ContactInfo contactInfo,
            AadhaarRef aadhaar,
            PanRef pan) {
        this.name = Objects.requireNonNull(name, "name");
        this.contactInfo = contactInfo == null ? ContactInfo.empty() : contactInfo;
        this.id = id;
        this.caseId = caseId;
        this.address = address;
        this.aadhaar = aadhaar;
        this.pan = pan;
    }

    /** Records a new person within a case's boundary. */
    public static Person record(
            Long caseId,
            PersonName name,
            Address address,
            ContactInfo contactInfo,
            AadhaarRef aadhaar,
            PanRef pan) {
        if (caseId == null) {
            throw new ValidationException("A person must belong to a case");
        }
        return new Person(null, caseId, name, address, contactInfo, aadhaar, pan);
    }

    /** Reconstitutes a persisted person. */
    public static Person rehydrate(
            Long id,
            Long caseId,
            PersonName name,
            Address address,
            ContactInfo contactInfo,
            AadhaarRef aadhaar,
            PanRef pan) {
        if (id == null) {
            throw new ValidationException("Persisted person requires an id");
        }
        return new Person(id, caseId, name, address, contactInfo, aadhaar, pan);
    }

    /** Updates the mutable identity/contact details of the person. */
    public void updateDetails(
            PersonName name, Address address, ContactInfo contactInfo, AadhaarRef aadhaar, PanRef pan) {
        this.name = Objects.requireNonNull(name, "name");
        this.address = address;
        this.contactInfo = contactInfo == null ? ContactInfo.empty() : contactInfo;
        this.aadhaar = aadhaar;
        this.pan = pan;
    }

    public Long id() {
        return id;
    }

    public Long caseId() {
        return caseId;
    }

    public PersonName name() {
        return name;
    }

    public Address address() {
        return address;
    }

    public ContactInfo contactInfo() {
        return contactInfo;
    }

    public AadhaarRef aadhaar() {
        return aadhaar;
    }

    public PanRef pan() {
        return pan;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Person that && id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id == null ? System.identityHashCode(this) : id.hashCode();
    }

    @Override
    public String toString() {
        return "Person[" + (id == null ? "new" : id) + ", " + name + "]";
    }
}
