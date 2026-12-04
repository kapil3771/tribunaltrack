package com.tribunaltrack.procedural.domain.model;

import static com.tribunaltrack.procedural.domain.model.ProceduralValidation.optional;
import static com.tribunaltrack.procedural.domain.model.ProceduralValidation.requireDate;
import static com.tribunaltrack.procedural.domain.model.ProceduralValidation.requireText;

import com.tribunaltrack.procedural.domain.vo.NoticeStatus;
import com.tribunaltrack.procedural.domain.vo.NoticeType;
import com.tribunaltrack.procedural.domain.vo.ServiceMethod;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A procedural notice and its service record (PROC-001). DRAFT → ISSUED →
 * SERVED | ACKNOWLEDGED | FAILED | RETURNED_UNSERVED. Service is never inferred:
 * SERVED/ACKNOWLEDGED require an explicit date and proof reference, FAILED
 * requires a reason.
 */
public final class Notice {

    private static final int ADDRESSEE_MAX = 300;
    private static final int REFERENCE_MAX = 500;
    private static final int REASON_MAX = 500;
    private static final int REMARKS_MAX = 1000;

    private final Long id;
    private final Long caseId;
    private final Long hearingId;
    private final Long orderId;
    private final NoticeType noticeType;
    private final String addressee;
    private final ServiceMethod serviceMethod;
    private final Long recordedBy;
    private final Instant createdAt;

    private NoticeStatus status;
    private LocalDate issuedDate;
    private LocalDate servedDate;
    private LocalDate acknowledgementDate;
    private String proofReference;
    private String acknowledgementReference;
    private String failureReason;
    private String remarks;
    private Long lastUpdatedBy;

    private Notice(
            Long id, Long caseId, Long hearingId, Long orderId, NoticeType noticeType,
            String addressee, ServiceMethod serviceMethod, NoticeStatus status, LocalDate issuedDate,
            LocalDate servedDate, LocalDate acknowledgementDate, String proofReference,
            String acknowledgementReference, String failureReason, String remarks, Long recordedBy,
            Long lastUpdatedBy, Instant createdAt) {
        if (caseId == null) {
            throw new ValidationException("A notice must belong to a case");
        }
        if (noticeType == null) {
            throw new ValidationException("A notice type is required");
        }
        if (serviceMethod == null) {
            throw new ValidationException("A service method is required");
        }
        this.id = id;
        this.caseId = caseId;
        this.hearingId = hearingId;
        this.orderId = orderId;
        this.noticeType = noticeType;
        this.addressee = requireText(addressee, "Addressee", ADDRESSEE_MAX);
        this.serviceMethod = serviceMethod;
        this.status = status == null ? NoticeStatus.DRAFT : status;
        this.issuedDate = issuedDate;
        this.servedDate = servedDate;
        this.acknowledgementDate = acknowledgementDate;
        this.proofReference = optional(proofReference, REFERENCE_MAX, "Proof reference");
        this.acknowledgementReference = optional(acknowledgementReference, REFERENCE_MAX, "Acknowledgement reference");
        this.failureReason = optional(failureReason, REASON_MAX, "Failure reason");
        this.remarks = optional(remarks, REMARKS_MAX, "Remarks");
        this.recordedBy = recordedBy;
        this.lastUpdatedBy = lastUpdatedBy;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
    }

    public static Notice draft(
            Long caseId, Long hearingId, Long orderId, NoticeType noticeType, String addressee,
            ServiceMethod serviceMethod, String remarks, Long actor) {
        return new Notice(null, caseId, hearingId, orderId, noticeType, addressee, serviceMethod,
                NoticeStatus.DRAFT, null, null, null, null, null, null, remarks, actor, actor,
                Instant.now());
    }

    public static Notice rehydrate(
            Long id, Long caseId, Long hearingId, Long orderId, NoticeType noticeType,
            String addressee, ServiceMethod serviceMethod, NoticeStatus status, LocalDate issuedDate,
            LocalDate servedDate, LocalDate acknowledgementDate, String proofReference,
            String acknowledgementReference, String failureReason, String remarks, Long recordedBy,
            Long lastUpdatedBy, Instant createdAt) {
        return new Notice(id, caseId, hearingId, orderId, noticeType, addressee, serviceMethod,
                status, issuedDate, servedDate, acknowledgementDate, proofReference,
                acknowledgementReference, failureReason, remarks, recordedBy, lastUpdatedBy, createdAt);
    }

    public void issue(LocalDate issuedDate, String remarks, Long actor) {
        if (status != NoticeStatus.DRAFT) {
            throw new ValidationException("Only a draft notice can be issued");
        }
        LocalDate issued = requireDate(issuedDate, "Issued date");
        String note = optional(remarks, REMARKS_MAX, "Remarks");
        this.status = NoticeStatus.ISSUED;
        this.issuedDate = issued;
        this.remarks = note;
        this.lastUpdatedBy = actor;
    }

    public void markServed(LocalDate servedDate, String proofReference, Long actor) {
        requireDispatched();
        LocalDate served = requireDate(servedDate, "Served date");
        String proof = requireText(proofReference, "Proof reference", REFERENCE_MAX);
        this.status = NoticeStatus.SERVED;
        this.servedDate = served;
        this.proofReference = proof;
        this.failureReason = null;
        this.lastUpdatedBy = actor;
    }

    public void acknowledge(LocalDate acknowledgementDate, String acknowledgementReference, Long actor) {
        requireDispatched();
        LocalDate ack = requireDate(acknowledgementDate, "Acknowledgement date");
        String reference = requireText(acknowledgementReference, "Acknowledgement reference", REFERENCE_MAX);
        this.status = NoticeStatus.ACKNOWLEDGED;
        this.acknowledgementDate = ack;
        this.acknowledgementReference = reference;
        if (this.servedDate == null) {
            this.servedDate = ack;
        }
        this.failureReason = null;
        this.lastUpdatedBy = actor;
    }

    public void markFailed(String reason, Long actor) {
        requireDispatched();
        String resolved = requireText(reason, "Failure reason", REASON_MAX);
        this.status = NoticeStatus.FAILED;
        this.failureReason = resolved;
        this.lastUpdatedBy = actor;
    }

    public void markReturnedUnserved(String reason, Long actor) {
        requireDispatched();
        String resolved = requireText(reason, "Return reason", REASON_MAX);
        this.status = NoticeStatus.RETURNED_UNSERVED;
        this.failureReason = resolved;
        this.lastUpdatedBy = actor;
    }

    private void requireDispatched() {
        if (status == NoticeStatus.DRAFT) {
            throw new ValidationException("A notice must be issued before service is recorded");
        }
        if (status == NoticeStatus.SERVED || status == NoticeStatus.ACKNOWLEDGED) {
            throw new ValidationException("Notice service has already been recorded");
        }
    }

    public Long id() {
        return id;
    }

    public Long caseId() {
        return caseId;
    }

    public Long hearingId() {
        return hearingId;
    }

    public Long orderId() {
        return orderId;
    }

    public NoticeType noticeType() {
        return noticeType;
    }

    public String addressee() {
        return addressee;
    }

    public ServiceMethod serviceMethod() {
        return serviceMethod;
    }

    public NoticeStatus status() {
        return status;
    }

    public LocalDate issuedDate() {
        return issuedDate;
    }

    public LocalDate servedDate() {
        return servedDate;
    }

    public LocalDate acknowledgementDate() {
        return acknowledgementDate;
    }

    public String proofReference() {
        return proofReference;
    }

    public String acknowledgementReference() {
        return acknowledgementReference;
    }

    public String failureReason() {
        return failureReason;
    }

    public String remarks() {
        return remarks;
    }

    public Long recordedBy() {
        return recordedBy;
    }

    public Long lastUpdatedBy() {
        return lastUpdatedBy;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
