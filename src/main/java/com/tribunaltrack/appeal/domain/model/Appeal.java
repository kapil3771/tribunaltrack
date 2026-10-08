package com.tribunaltrack.appeal.domain.model;

import com.tribunaltrack.appeal.domain.vo.AppealStatus;
import com.tribunaltrack.appeal.domain.vo.AppellateForum;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.time.LocalDate;

/**
 * An appeal against a Tribunal award and its stay sub-state (APL-001).
 *
 * <p>A stay is independent of {@link AppealStatus}: an appeal remains ADMITTED
 * while a stay is in force, and "stay active" means granted-on is set and
 * lifted-on is not. Disposal and remand are terminal appeal outcomes; the case
 * is never closed or revived automatically from an appeal.
 */
public final class Appeal {

    private static final int NUMBER_MAX = 120;
    private static final int PARTY_MAX = 300;
    private static final int REFERENCE_MAX = 500;
    private static final int NOTE_MAX = 1000;
    private static final int OUTCOME_MAX = 2000;

    private final Long id;
    private final Long caseId;
    private final Long awardId;
    private final AppellateForum forum;
    private final String appealNumber;
    private final LocalDate filedOn;
    private final String appellant;
    private final String respondent;
    private final Long recordedBy;
    private final Instant createdAt;

    private AppealStatus status;
    private LocalDate stayGrantedOn;
    private LocalDate stayLiftedOn;
    private String stayOrderReference;
    private String stayModificationNote;
    private LocalDate disposalDate;
    private String disposalOutcome;
    private String remandOrderReference;
    private Long lastUpdatedBy;

    private Appeal(
            Long id, Long caseId, Long awardId, AppellateForum forum, String appealNumber,
            LocalDate filedOn, String appellant, String respondent, AppealStatus status,
            LocalDate stayGrantedOn, LocalDate stayLiftedOn, String stayOrderReference,
            String stayModificationNote, LocalDate disposalDate, String disposalOutcome,
            String remandOrderReference, Long recordedBy, Long lastUpdatedBy, Instant createdAt) {
        if (caseId == null) {
            throw new ValidationException("An appeal must belong to a case");
        }
        if (forum == null) {
            throw new ValidationException("An appellate forum is required");
        }
        this.id = id;
        this.caseId = caseId;
        this.awardId = awardId;
        this.forum = forum;
        this.appealNumber = requireText(appealNumber, "Appeal number", NUMBER_MAX);
        this.filedOn = requireDate(filedOn, "Filed-on date");
        this.appellant = requireText(appellant, "Appellant", PARTY_MAX);
        this.respondent = optional(respondent, PARTY_MAX, "Respondent");
        this.status = status == null ? AppealStatus.FILED : status;
        this.stayGrantedOn = stayGrantedOn;
        this.stayLiftedOn = stayLiftedOn;
        this.stayOrderReference = optional(stayOrderReference, REFERENCE_MAX, "Stay order reference");
        this.stayModificationNote = optional(stayModificationNote, NOTE_MAX, "Stay modification note");
        this.disposalDate = disposalDate;
        this.disposalOutcome = optional(disposalOutcome, OUTCOME_MAX, "Disposal outcome");
        this.remandOrderReference = optional(remandOrderReference, REFERENCE_MAX, "Remand order reference");
        this.recordedBy = recordedBy;
        this.lastUpdatedBy = lastUpdatedBy;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
        if (stayGrantedOn != null && stayOrderReference == null) {
            throw new ValidationException("A granted stay requires an order reference");
        }
        if (stayLiftedOn != null && stayGrantedOn == null) {
            throw new ValidationException("A stay cannot be lifted before it is granted");
        }
    }

    public static Appeal file(
            Long caseId, Long awardId, AppellateForum forum, String appealNumber, LocalDate filedOn,
            String appellant, String respondent, Long actor) {
        return new Appeal(null, caseId, awardId, forum, appealNumber, filedOn, appellant, respondent,
                AppealStatus.FILED, null, null, null, null, null, null, null, actor, actor,
                Instant.now());
    }

    public static Appeal rehydrate(
            Long id, Long caseId, Long awardId, AppellateForum forum, String appealNumber,
            LocalDate filedOn, String appellant, String respondent, AppealStatus status,
            LocalDate stayGrantedOn, LocalDate stayLiftedOn, String stayOrderReference,
            String stayModificationNote, LocalDate disposalDate, String disposalOutcome,
            String remandOrderReference, Long recordedBy, Long lastUpdatedBy, Instant createdAt) {
        return new Appeal(id, caseId, awardId, forum, appealNumber, filedOn, appellant, respondent,
                status, stayGrantedOn, stayLiftedOn, stayOrderReference, stayModificationNote,
                disposalDate, disposalOutcome, remandOrderReference, recordedBy, lastUpdatedBy, createdAt);
    }

    public void admit(Long actor) {
        if (status != AppealStatus.FILED) {
            throw new ValidationException("Only a filed appeal can be admitted");
        }
        this.status = AppealStatus.ADMITTED;
        this.lastUpdatedBy = actor;
    }

    public void grantStay(LocalDate grantedOn, String orderReference, Long actor) {
        requireOpen();
        if (stayGrantedOn != null && stayLiftedOn == null) {
            throw new ValidationException("A stay is already in force on this appeal");
        }
        LocalDate granted = requireDate(grantedOn, "Stay granted-on date");
        String reference = requireText(orderReference, "Stay order reference", REFERENCE_MAX);
        this.stayGrantedOn = granted;
        this.stayOrderReference = reference;
        this.stayLiftedOn = null;
        this.lastUpdatedBy = actor;
    }

    public void modifyStay(String note, Long actor) {
        if (!stayActive()) {
            throw new ValidationException("There is no stay in force to modify");
        }
        String resolved = requireText(note, "Stay modification note", NOTE_MAX);
        this.stayModificationNote = resolved;
        this.lastUpdatedBy = actor;
    }

    public void liftStay(LocalDate liftedOn, Long actor) {
        if (!stayActive()) {
            throw new ValidationException("There is no stay in force to lift");
        }
        LocalDate lifted = requireDate(liftedOn, "Stay lifted-on date");
        this.stayLiftedOn = lifted;
        this.lastUpdatedBy = actor;
    }

    public void dispose(LocalDate disposalDate, String outcome, Long actor) {
        requireOpen();
        LocalDate date = requireDate(disposalDate, "Disposal date");
        String result = requireText(outcome, "Disposal outcome", OUTCOME_MAX);
        this.status = AppealStatus.DISPOSED;
        this.disposalDate = date;
        this.disposalOutcome = result;
        this.remandOrderReference = null;
        this.stayLiftedOn = this.stayLiftedOn == null && stayGrantedOn != null
                ? date : this.stayLiftedOn;
        this.lastUpdatedBy = actor;
    }

    public void remand(LocalDate disposalDate, String remandOrderReference, Long actor) {
        requireOpen();
        LocalDate date = requireDate(disposalDate, "Remand date");
        String reference = requireText(remandOrderReference, "Remand order reference", REFERENCE_MAX);
        this.status = AppealStatus.REMANDED;
        this.disposalDate = date;
        this.remandOrderReference = reference;
        this.disposalOutcome = null;
        this.stayLiftedOn = this.stayLiftedOn == null && stayGrantedOn != null
                ? date : this.stayLiftedOn;
        this.lastUpdatedBy = actor;
    }

    public void withdraw(String reason, Long actor) {
        requireOpen();
        String result = requireText(reason, "Withdrawal reason", OUTCOME_MAX);
        this.status = AppealStatus.WITHDRAWN;
        this.disposalOutcome = result;
        this.stayLiftedOn = this.stayLiftedOn == null ? LocalDate.now() : this.stayLiftedOn;
        this.lastUpdatedBy = actor;
    }

    /** Whether a stay is currently in force. */
    public boolean stayActive() {
        return stayGrantedOn != null && stayLiftedOn == null;
    }

    private void requireOpen() {
        if (status == AppealStatus.DISPOSED || status == AppealStatus.REMANDED
                || status == AppealStatus.WITHDRAWN) {
            throw new ValidationException("Appeal is already " + status);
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

    public Long awardId() {
        return awardId;
    }

    public AppellateForum forum() {
        return forum;
    }

    public String appealNumber() {
        return appealNumber;
    }

    public LocalDate filedOn() {
        return filedOn;
    }

    public String appellant() {
        return appellant;
    }

    public String respondent() {
        return respondent;
    }

    public AppealStatus status() {
        return status;
    }

    public LocalDate stayGrantedOn() {
        return stayGrantedOn;
    }

    public LocalDate stayLiftedOn() {
        return stayLiftedOn;
    }

    public String stayOrderReference() {
        return stayOrderReference;
    }

    public String stayModificationNote() {
        return stayModificationNote;
    }

    public LocalDate disposalDate() {
        return disposalDate;
    }

    public String disposalOutcome() {
        return disposalOutcome;
    }

    public String remandOrderReference() {
        return remandOrderReference;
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
