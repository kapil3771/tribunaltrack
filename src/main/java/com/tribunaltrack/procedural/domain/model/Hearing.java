package com.tribunaltrack.procedural.domain.model;

import com.tribunaltrack.procedural.domain.vo.HearingPurpose;
import com.tribunaltrack.procedural.domain.vo.HearingStatus;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A scheduled Tribunal hearing (PROC-002). Lifecycle: SCHEDULED →
 * HELD | ADJOURNED | CANCELLED. HELD, ADJOURNED and CANCELLED are terminal.
 * An adjournment always states its reason; a held hearing always records the
 * date it was held.
 */
public final class Hearing {

    private static final int LOCATION_MAX = 200;
    private static final int NOTES_MAX = 2000;
    private static final int REASON_MAX = 1000;
    private static final int TIME_MAX = 10;

    private final Long id;
    private final Long caseId;
    private final HearingPurpose purpose;
    private final Long recordedBy;
    private final Instant createdAt;

    private HearingStatus status;
    private LocalDate scheduledDate;
    private String scheduledTime;
    private String location;
    private String outcomeNotes;
    private LocalDate heldOn;
    private String adjournmentReason;
    private LocalDate nextHearingDate;
    private Long lastUpdatedBy;

    private Hearing(
            Long id,
            Long caseId,
            HearingPurpose purpose,
            HearingStatus status,
            LocalDate scheduledDate,
            String scheduledTime,
            String location,
            String outcomeNotes,
            LocalDate heldOn,
            String adjournmentReason,
            LocalDate nextHearingDate,
            Long recordedBy,
            Long lastUpdatedBy,
            Instant createdAt) {
        if (caseId == null) {
            throw new ValidationException("A hearing must belong to a case");
        }
        if (purpose == null) {
            throw new ValidationException("A hearing purpose is required");
        }
        this.id = id;
        this.caseId = caseId;
        this.purpose = purpose;
        this.status = status == null ? HearingStatus.SCHEDULED : status;
        this.scheduledDate = requireDate(scheduledDate, "Scheduled date");
        this.scheduledTime = optional(scheduledTime, TIME_MAX, "Scheduled time");
        this.location = optional(location, LOCATION_MAX, "Location");
        this.outcomeNotes = optional(outcomeNotes, NOTES_MAX, "Outcome notes");
        this.heldOn = heldOn;
        this.adjournmentReason = optional(adjournmentReason, REASON_MAX, "Adjournment reason");
        this.nextHearingDate = nextHearingDate;
        this.recordedBy = recordedBy;
        this.lastUpdatedBy = lastUpdatedBy;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
    }

    public static Hearing schedule(
            Long caseId, HearingPurpose purpose, LocalDate scheduledDate, String scheduledTime,
            String location, Long actor) {
        return new Hearing(null, caseId, purpose, HearingStatus.SCHEDULED, scheduledDate,
                scheduledTime, location, null, null, null, null, actor, actor, Instant.now());
    }

    public static Hearing rehydrate(
            Long id, Long caseId, HearingPurpose purpose, HearingStatus status,
            LocalDate scheduledDate, String scheduledTime, String location, String outcomeNotes,
            LocalDate heldOn, String adjournmentReason, LocalDate nextHearingDate, Long recordedBy,
            Long lastUpdatedBy, Instant createdAt) {
        return new Hearing(id, caseId, purpose, status, scheduledDate, scheduledTime, location,
                outcomeNotes, heldOn, adjournmentReason, nextHearingDate, recordedBy, lastUpdatedBy,
                createdAt);
    }

    public void reschedule(LocalDate scheduledDate, String scheduledTime, String location, Long actor) {
        requireOpen();
        LocalDate date = requireDate(scheduledDate, "Scheduled date");
        String time = optional(scheduledTime, TIME_MAX, "Scheduled time");
        String place = optional(location, LOCATION_MAX, "Location");
        this.scheduledDate = date;
        this.scheduledTime = time;
        this.location = place;
        this.lastUpdatedBy = actor;
    }

    public void recordHeld(LocalDate heldOn, String outcomeNotes, Long actor) {
        requireOpen();
        LocalDate held = requireDate(heldOn, "Held-on date");
        String notes = optional(outcomeNotes, NOTES_MAX, "Outcome notes");
        this.status = HearingStatus.HELD;
        this.heldOn = held;
        this.outcomeNotes = notes;
        this.adjournmentReason = null;
        this.nextHearingDate = null;
        this.lastUpdatedBy = actor;
    }

    public void adjourn(String reason, LocalDate nextHearingDate, Long actor) {
        requireOpen();
        String resolved = requireText(reason, "Adjournment reason", REASON_MAX);
        this.status = HearingStatus.ADJOURNED;
        this.adjournmentReason = resolved;
        this.nextHearingDate = nextHearingDate;
        this.heldOn = null;
        this.lastUpdatedBy = actor;
    }

    public void cancel(String reason, Long actor) {
        requireOpen();
        String resolved = requireText(reason, "Cancellation reason", REASON_MAX);
        this.status = HearingStatus.CANCELLED;
        this.adjournmentReason = resolved;
        this.heldOn = null;
        this.nextHearingDate = null;
        this.lastUpdatedBy = actor;
    }

    private void requireOpen() {
        if (status != HearingStatus.SCHEDULED) {
            throw new ValidationException("A hearing that is " + status + " can no longer be changed");
        }
    }

    private static LocalDate requireDate(LocalDate value, String label) {
        if (value == null) {
            throw new ValidationException(label + " is required");
        }
        return value;
    }

    private static String requireText(String value, String label, int max) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + " is required");
        }
        return bound(value.trim(), label, max);
    }

    private static String optional(String value, int max, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return bound(value.trim(), label, max);
    }

    private static String bound(String value, String label, int max) {
        if (value.length() > max) {
            throw new ValidationException(label + " must not exceed " + max + " characters");
        }
        return value;
    }

    public Long id() {
        return id;
    }

    public Long caseId() {
        return caseId;
    }

    public HearingPurpose purpose() {
        return purpose;
    }

    public HearingStatus status() {
        return status;
    }

    public LocalDate scheduledDate() {
        return scheduledDate;
    }

    public String scheduledTime() {
        return scheduledTime;
    }

    public String location() {
        return location;
    }

    public String outcomeNotes() {
        return outcomeNotes;
    }

    public LocalDate heldOn() {
        return heldOn;
    }

    public String adjournmentReason() {
        return adjournmentReason;
    }

    public LocalDate nextHearingDate() {
        return nextHearingDate;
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
