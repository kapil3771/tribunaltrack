package com.tribunaltrack.forms.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "form_copies")
public class FormCopyJpaEntity extends BaseEntity {
    @Column(name = "form_submission_id", nullable = false) private Long formSubmissionId;
    @Column(name = "case_id", nullable = false) private Long caseId;
    @Column(name = "recipient_kind", nullable = false, length = 20) private String recipientKind;
    @Column(name = "recipient_user_id") private Long recipientUserId;
    @Column(name = "recipient_label", nullable = false, length = 200) private String recipientLabel;
    @Column(nullable = false, length = 20) private String status;
    @Column(name = "delivered_at") private Instant deliveredAt;
    @Column(name = "acknowledged_at") private Instant acknowledgedAt;
    @Column(name = "last_error", length = 500) private String lastError;

    public Long getFormSubmissionId() { return formSubmissionId; }
    public void setFormSubmissionId(Long formSubmissionId) { this.formSubmissionId = formSubmissionId; }
    public Long getCaseId() { return caseId; }
    public void setCaseId(Long caseId) { this.caseId = caseId; }
    public String getRecipientKind() { return recipientKind; }
    public void setRecipientKind(String recipientKind) { this.recipientKind = recipientKind; }
    public Long getRecipientUserId() { return recipientUserId; }
    public void setRecipientUserId(Long recipientUserId) { this.recipientUserId = recipientUserId; }
    public String getRecipientLabel() { return recipientLabel; }
    public void setRecipientLabel(String recipientLabel) { this.recipientLabel = recipientLabel; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(Instant deliveredAt) { this.deliveredAt = deliveredAt; }
    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public void setAcknowledgedAt(Instant acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
}
