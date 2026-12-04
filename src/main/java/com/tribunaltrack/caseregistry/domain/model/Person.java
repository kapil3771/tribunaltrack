package com.tribunaltrack.caseregistry.domain.model;

import com.tribunaltrack.caseregistry.domain.vo.AadhaarRef;
import com.tribunaltrack.caseregistry.domain.vo.Address;
import com.tribunaltrack.caseregistry.domain.vo.ContactInfo;
import com.tribunaltrack.caseregistry.domain.vo.PanRef;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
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
    private VerificationStatus verificationStatus;
    private Instant verifiedAt;
    private Long verifiedBy;

    private Person(
            Long id,
            Long caseId,
            PersonName name,
            Address address,
            ContactInfo contactInfo,
            AadhaarRef aadhaar,
            PanRef pan,
            VerificationStatus verificationStatus,
            Instant verifiedAt,
            Long verifiedBy) {
        this.name = Objects.requireNonNull(name, "name");
        this.contactInfo = contactInfo == null ? ContactInfo.empty() : contactInfo;
        this.id = id;
        this.caseId = caseId;
        this.address = address;
        this.aadhaar = aadhaar;
        this.pan = pan;
        this.verificationStatus = verificationStatus == null
                ? VerificationStatus.UNVERIFIED
                : verificationStatus;
        this.verifiedAt = verifiedAt;
        this.verifiedBy = verifiedBy;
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
        return new Person(null, caseId, name, address, contactInfo, aadhaar, pan,
                VerificationStatus.UNVERIFIED, null, null);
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
        return rehydrate(id, caseId, name, address, contactInfo, aadhaar, pan,
                VerificationStatus.UNVERIFIED, null, null);
    }

    /** Reconstitutes a persisted person including its verification state. */
    public static Person rehydrate(
            Long id,
            Long caseId,
            PersonName name,
            Address address,
            ContactInfo contactInfo,
            AadhaarRef aadhaar,
            PanRef pan,
            VerificationStatus verificationStatus,
            Instant verifiedAt,
            Long verifiedBy) {
        if (id == null) {
            throw new ValidationException("Persisted person requires an id");
        }
        return new Person(id, caseId, name, address, contactInfo, aadhaar, pan,
                verificationStatus, verifiedAt, verifiedBy);
    }

    /** Updates the mutable identity/contact details of the person. */
    public void updateDetails(
            PersonName name, Address address, ContactInfo contactInfo, AadhaarRef aadhaar, PanRef pan) {
        this.name = Objects.requireNonNull(name, "name");
        this.address = address;
        this.contactInfo = contactInfo == null ? ContactInfo.empty() : contactInfo;
        this.aadhaar = aadhaar;
        this.pan = pan;
        // Identity/contact changes invalidate a prior verification: it must be
        // re-established against the amended details.
        this.verificationStatus = VerificationStatus.UNVERIFIED;
        this.verifiedAt = null;
        this.verifiedBy = null;
    }

    /**
     * Records that an authorized staff member verified this stakeholder record.
     * Idempotent: verifying an already-verified record changes nothing.
     */
    public boolean verify(Long actorUserId, Instant when) {
        if (actorUserId == null) {
            throw new ValidationException("Verification requires the verifying staff user");
        }
        if (verificationStatus == VerificationStatus.VERIFIED) {
            return false;
        }
        this.verificationStatus = VerificationStatus.VERIFIED;
        this.verifiedAt = Objects.requireNonNull(when, "when");
        this.verifiedBy = actorUserId;
        return true;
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

    public VerificationStatus verificationStatus() {
        return verificationStatus;
    }

    public Instant verifiedAt() {
        return verifiedAt;
    }

    public Long verifiedBy() {
        return verifiedBy;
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
