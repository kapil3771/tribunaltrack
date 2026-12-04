package com.tribunaltrack.forms.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "form_submissions")
public class FormSubmissionJpaEntity extends BaseEntity {
    @Column(name = "case_id", nullable = false) private Long caseId;
    @Column(name = "form_number", nullable = false, length = 10) private String formNumber;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload_json", nullable = false, columnDefinition = "jsonb") private String payloadJson;
    @Column(name = "submitted_by", nullable = false) private Long submittedBy;
    @Column(name = "submitted_at", nullable = false) private Instant submittedAt;
    @Column(nullable = false, length = 30) private String status;
    @Column(name = "insurance_policy_id") private Long insurancePolicyId;

    public Long getCaseId() { return caseId; }
    public void setCaseId(Long caseId) { this.caseId = caseId; }
    public String getFormNumber() { return formNumber; }
    public void setFormNumber(String formNumber) { this.formNumber = formNumber; }
    public String getPayloadJson() { return payloadJson; }
    public void setPayloadJson(String payloadJson) { this.payloadJson = payloadJson; }
    public Long getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(Long submittedBy) { this.submittedBy = submittedBy; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getInsurancePolicyId() { return insurancePolicyId; }
    public void setInsurancePolicyId(Long insurancePolicyId) { this.insurancePolicyId = insurancePolicyId; }
}
