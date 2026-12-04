package com.tribunaltrack.forms.infra.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "form_locks")
public class FormLockJpaEntity {
    @Id @Column(name = "form_submission_id") private Long formSubmissionId;
    @Column(name = "locked_at", nullable = false) private Instant lockedAt;
    @Column(name = "locked_by", nullable = false) private Long lockedBy;

    public Long getFormSubmissionId() { return formSubmissionId; }
    public void setFormSubmissionId(Long value) { this.formSubmissionId = value; }
    public Instant getLockedAt() { return lockedAt; }
    public void setLockedAt(Instant value) { this.lockedAt = value; }
    public Long getLockedBy() { return lockedBy; }
    public void setLockedBy(Long value) { this.lockedBy = value; }
}
