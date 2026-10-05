package com.tribunaltrack.forms.domain.model;

import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.exception.FormLockedException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.Objects;

/** One legally faithful statutory-form submission, locked immediately on submit. */
public final class FormSubmission {
    private final Long id;
    private final Long caseId;
    private final FormNumber formNumber;
    private final String payloadJson;
    private final Long submittedBy;
    private final Instant submittedAt;
    private final FormStatus status;
    private final FormLock lock;
    private final Long insurancePolicyId;

    private FormSubmission(Long id, Long caseId, FormNumber formNumber, String payloadJson,
            Long submittedBy, Instant submittedAt, FormStatus status, FormLock lock,
            Long insurancePolicyId) {
        this.id = id;
        this.caseId = Objects.requireNonNull(caseId, "caseId");
        this.formNumber = Objects.requireNonNull(formNumber, "formNumber");
        this.payloadJson = requirePayload(payloadJson);
        this.submittedBy = Objects.requireNonNull(submittedBy, "submittedBy");
        this.submittedAt = Objects.requireNonNull(submittedAt, "submittedAt");
        this.status = Objects.requireNonNull(status, "status");
        this.lock = Objects.requireNonNull(lock, "lock");
        this.insurancePolicyId = insurancePolicyId;
    }

    public static FormSubmission submit(Long caseId, FormNumber number, String payloadJson,
            Long submittedBy, Instant submittedAt) {
        return submit(caseId, number, payloadJson, submittedBy, submittedAt, null);
    }

    /**
     * Submits a form, optionally scoping it to an insurance policy (Form XI only).
     */
    public static FormSubmission submit(Long caseId, FormNumber number, String payloadJson,
            Long submittedBy, Instant submittedAt, Long insurancePolicyId) {
        if (caseId == null || submittedBy == null) {
            throw new ValidationException("Case and submitting user are required");
        }
        Instant timestamp = submittedAt == null ? Instant.now() : submittedAt;
        return new FormSubmission(null, caseId, number, payloadJson, submittedBy, timestamp,
                FormStatus.SUBMITTED, new FormLock(timestamp, submittedBy), insurancePolicyId);
    }

    public static FormSubmission rehydrate(Long id, Long caseId, FormNumber number,
            String payloadJson, Long submittedBy, Instant submittedAt, FormStatus status,
            Instant lockedAt, Long lockedBy) {
        return rehydrate(id, caseId, number, payloadJson, submittedBy, submittedAt, status,
                lockedAt, lockedBy, null);
    }

    public static FormSubmission rehydrate(Long id, Long caseId, FormNumber number,
            String payloadJson, Long submittedBy, Instant submittedAt, FormStatus status,
            Instant lockedAt, Long lockedBy, Long insurancePolicyId) {
        if (id == null) throw new ValidationException("Persisted form requires an id");
        return new FormSubmission(id, caseId, number, payloadJson, submittedBy, submittedAt,
                status, new FormLock(lockedAt, lockedBy), insurancePolicyId);
    }

    public void rejectMutation() {
        throw new FormLockedException("Form " + formNumber + " for case " + caseId
                + " is locked after submission");
    }

    private static String requirePayload(String payload) {
        if (payload == null || payload.isBlank()) throw new ValidationException("Form payload is required");
        return payload;
    }

    public Long id() { return id; }
    public Long caseId() { return caseId; }
    public FormNumber formNumber() { return formNumber; }
    public String payloadJson() { return payloadJson; }
    public Long submittedBy() { return submittedBy; }
    public Instant submittedAt() { return submittedAt; }
    public FormStatus status() { return status; }
    public FormLock lock() { return lock; }
    /** Policy this submission is scoped to ({@code null} for all non-XI forms and legacy rows). */
    public Long insurancePolicyId() { return insurancePolicyId; }
}
