package com.tribunaltrack.postaward.domain.model;

import com.tribunaltrack.postaward.domain.vo.ObligationCategory;
import com.tribunaltrack.postaward.domain.vo.ObligationParty;
import com.tribunaltrack.postaward.domain.vo.ObligationStatus;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A single tracked post-award duty (Decision B, docs/decisions/
 * MACT_POST_AWARD_LIFECYCLE.md). Deliberately independent of award status, case
 * status, and MACAD servicing: an obligation is {@code COMPLETED} only when an
 * authorised user records an evidence reference, never because a date passed or
 * because another object changed state.
 *
 * <p>The responsible party is fixed by the {@link ObligationCategory}; the
 * record additionally stores the recipient, an optional (sourced) due date, the
 * completion/submission facts, the outcome, and the audit-linked actors.
 */
public final class PostAwardObligation {

    private static final int RECIPIENT_MAX = 200;
    private static final int SOURCE_MAX = 200;
    private static final int EVIDENCE_MAX = 500;
    private static final int OUTCOME_MAX = 1000;
    private static final int REASON_MAX = 500;

    private final Long id;
    private final Long caseId;
    private final Long awardId;
    private final ObligationCategory category;
    private final String recipient;
    private final LocalDate dueDate;
    private final String dueDateSource;
    private final Long createdBy;
    private final Instant createdAt;

    private ObligationStatus status;
    private LocalDate submittedAt;
    private LocalDate completedAt;
    private String evidenceReference;
    private String outcome;
    private String cancellationReason;
    private Long lastUpdatedBy;

    private PostAwardObligation(
            Long id,
            Long caseId,
            Long awardId,
            ObligationCategory category,
            String recipient,
            LocalDate dueDate,
            String dueDateSource,
            Long createdBy,
            Instant createdAt,
            ObligationStatus status,
            LocalDate submittedAt,
            LocalDate completedAt,
            String evidenceReference,
            String outcome,
            String cancellationReason,
            Long lastUpdatedBy) {
        if (caseId == null) {
            throw new ValidationException("A post-award obligation must belong to a case");
        }
        if (category == null) {
            throw new ValidationException("An obligation category is required");
        }
        this.id = id;
        this.caseId = caseId;
        this.awardId = awardId;
        this.category = category;
        this.recipient = requireText(recipient, "Recipient", RECIPIENT_MAX);
        this.dueDate = dueDate;
        this.dueDateSource = resolveDueDateSource(dueDate, dueDateSource);
        this.createdBy = createdBy;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
        this.status = status == null ? ObligationStatus.OPEN : status;
        this.submittedAt = submittedAt;
        this.completedAt = completedAt;
        this.evidenceReference = evidenceReference;
        this.outcome = outcome;
        this.cancellationReason = cancellationReason;
        this.lastUpdatedBy = lastUpdatedBy;
    }

    /** Creates a new {@code OPEN} obligation; the party is derived from the category. */
    public static PostAwardObligation open(
            Long caseId,
            Long awardId,
            ObligationCategory category,
            String recipient,
            LocalDate dueDate,
            String dueDateSource,
            Long createdBy) {
        return new PostAwardObligation(null, caseId, awardId, category, recipient, dueDate,
                dueDateSource, createdBy, Instant.now(), ObligationStatus.OPEN, null, null, null,
                null, null, createdBy);
    }

    /** Rehydrates a persisted obligation without re-running lifecycle guards. */
    public static PostAwardObligation rehydrate(
            Long id,
            Long caseId,
            Long awardId,
            ObligationCategory category,
            String recipient,
            LocalDate dueDate,
            String dueDateSource,
            ObligationStatus status,
            LocalDate submittedAt,
            LocalDate completedAt,
            String evidenceReference,
            String outcome,
            String cancellationReason,
            Long createdBy,
            Long lastUpdatedBy,
            Instant createdAt) {
        return new PostAwardObligation(id, caseId, awardId, category, recipient, dueDate,
                dueDateSource, createdBy, createdAt, status, submittedAt, completedAt,
                evidenceReference, outcome, cancellationReason, lastUpdatedBy);
    }

    /** OPEN → SUBMITTED. Requires a submission date and an evidence reference. */
    public void markSubmitted(LocalDate submittedAt, String evidenceReference, Long actor) {
        if (status != ObligationStatus.OPEN) {
            throw new ValidationException("Only an open obligation can be marked submitted");
        }
        if (submittedAt == null) {
            throw new ValidationException("A submission date is required");
        }
        this.evidenceReference = requireEvidence(evidenceReference);
        this.submittedAt = submittedAt;
        this.status = ObligationStatus.SUBMITTED;
        this.lastUpdatedBy = actor;
    }

    /**
     * OPEN/SUBMITTED → COMPLETED. Completion always requires evidence and a
     * recorded outcome; this is what stops an external duty being reported done
     * merely because an internal user created the record.
     */
    public void markCompleted(
            LocalDate completedAt, String evidenceReference, String outcome, Long actor) {
        if (status != ObligationStatus.OPEN && status != ObligationStatus.SUBMITTED) {
            throw new ValidationException(
                    "Only an open or submitted obligation can be completed");
        }
        if (completedAt == null) {
            throw new ValidationException("A completion date is required");
        }
        this.evidenceReference = requireEvidence(evidenceReference);
        this.outcome = requireText(outcome, "Outcome", OUTCOME_MAX);
        this.completedAt = completedAt;
        this.status = ObligationStatus.COMPLETED;
        this.lastUpdatedBy = actor;
    }

    /** OPEN/SUBMITTED → CANCELLED for a documented exception. Requires a reason. */
    public void cancel(String reason, Long actor) {
        if (status != ObligationStatus.OPEN && status != ObligationStatus.SUBMITTED) {
            throw new ValidationException(
                    "Only an open or submitted obligation can be cancelled");
        }
        this.cancellationReason = requireText(reason, "Cancellation reason", REASON_MAX);
        this.status = ObligationStatus.CANCELLED;
        this.lastUpdatedBy = actor;
    }

    private static String requireEvidence(String evidenceReference) {
        return requireText(evidenceReference, "Evidence reference", EVIDENCE_MAX);
    }

    private static String resolveDueDateSource(LocalDate dueDate, String dueDateSource) {
        boolean hasDate = dueDate != null;
        boolean hasSource = dueDateSource != null && !dueDateSource.isBlank();
        if (hasDate && !hasSource) {
            throw new ValidationException(
                    "A due date requires a source (verified clause or Tribunal order)");
        }
        if (!hasDate && hasSource) {
            throw new ValidationException("A due-date source requires a due date");
        }
        return hasSource ? dueDateSource.trim() : null;
    }

    private static String requireText(String value, String label, int max) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + " is required");
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new ValidationException(label + " must not exceed " + max + " characters");
        }
        return trimmed;
    }

    public Long id() {
        return id;
    }

    public Long caseId() {
        return caseId;
    }

    public Long awardId() {
        return awardId;
    }

    public ObligationCategory category() {
        return category;
    }

    public ObligationParty responsibleParty() {
        return category.responsibleParty();
    }

    public boolean tribunalControlled() {
        return category.tribunalControlled();
    }

    public String recipient() {
        return recipient;
    }

    public LocalDate dueDate() {
        return dueDate;
    }

    public String dueDateSource() {
        return dueDateSource;
    }

    public ObligationStatus status() {
        return status;
    }

    public LocalDate submittedAt() {
        return submittedAt;
    }

    public LocalDate completedAt() {
        return completedAt;
    }

    public String evidenceReference() {
        return evidenceReference;
    }

    public String outcome() {
        return outcome;
    }

    public String cancellationReason() {
        return cancellationReason;
    }

    public Long createdBy() {
        return createdBy;
    }

    public Long lastUpdatedBy() {
        return lastUpdatedBy;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
