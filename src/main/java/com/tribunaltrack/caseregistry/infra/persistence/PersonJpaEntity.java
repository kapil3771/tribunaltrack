package com.tribunaltrack.caseregistry.infra.persistence;

import com.tribunaltrack.caseregistry.infra.persistence.converter.AadhaarPiiConverter;
import com.tribunaltrack.caseregistry.infra.persistence.converter.AddressPiiConverter;
import com.tribunaltrack.caseregistry.infra.persistence.converter.EmailPiiConverter;
import com.tribunaltrack.caseregistry.infra.persistence.converter.MobilePiiConverter;
import com.tribunaltrack.caseregistry.infra.persistence.converter.PanPiiConverter;
import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * JPA row mapping for the {@code persons} table (Blueprint §4, M:1 case). The
 * {@code case_id} FK is stored as a plain column: persons are referenced by id
 * across the Case Registry rather than navigated as a JPA association, keeping the
 * aggregate boundaries explicit.
 */
@Entity
@Table(name = "persons")
public class PersonJpaEntity extends BaseEntity {

    @Column(name = "case_id", nullable = false)
    private Long caseId;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    // PII columns are stored as authenticated ciphertext (SEC-001); the column
    // lengths below accommodate the Base64 envelope on top of the plaintext bound.
    @Convert(converter = AddressPiiConverter.class)
    @Column(name = "address", length = 2048)
    private String address;

    @Convert(converter = MobilePiiConverter.class)
    @Column(name = "mobile_number", length = 256)
    private String mobileNumber;

    @Convert(converter = EmailPiiConverter.class)
    @Column(name = "email", length = 512)
    private String email;

    @Convert(converter = AadhaarPiiConverter.class)
    @Column(name = "aadhaar_number", length = 128)
    private String aadhaarNumber;

    @Convert(converter = PanPiiConverter.class)
    @Column(name = "pan_number", length = 128)
    private String panNumber;

    @Column(name = "verification_status", nullable = false, length = 20)
    private String verificationStatus;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "verified_by")
    private Long verifiedBy;

    public PersonJpaEntity() {
        // JPA + persistence mapper (populated via setters)
    }

    public Long getCaseId() {
        return caseId;
    }

    public void setCaseId(Long caseId) {
        this.caseId = caseId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public void setMobileNumber(String mobileNumber) {
        this.mobileNumber = mobileNumber;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getAadhaarNumber() {
        return aadhaarNumber;
    }

    public void setAadhaarNumber(String aadhaarNumber) {
        this.aadhaarNumber = aadhaarNumber;
    }

    public String getPanNumber() {
        return panNumber;
    }

    public void setPanNumber(String panNumber) {
        this.panNumber = panNumber;
    }

    public String getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(String verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public void setVerifiedAt(Instant verifiedAt) {
        this.verifiedAt = verifiedAt;
    }

    public Long getVerifiedBy() {
        return verifiedBy;
    }

    public void setVerifiedBy(Long verifiedBy) {
        this.verifiedBy = verifiedBy;
    }
}
