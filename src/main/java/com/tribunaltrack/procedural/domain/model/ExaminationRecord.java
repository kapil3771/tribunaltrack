package com.tribunaltrack.procedural.domain.model;

import static com.tribunaltrack.procedural.domain.model.ProceduralValidation.optional;
import static com.tribunaltrack.procedural.domain.model.ProceduralValidation.requireDate;
import static com.tribunaltrack.procedural.domain.model.ProceduralValidation.requireText;

import com.tribunaltrack.procedural.domain.vo.ExaminationType;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A record of an examination conducted by the Tribunal (PROC-005, IEA s.165).
 * A WITNESS examination names the witness; a PARTY examination names either a
 * person on the case file or a party by name.
 */
public final class ExaminationRecord {

    private static final int NAME_MAX = 200;
    private static final int SUMMARY_MAX = 4000;

    private final Long id;
    private final Long caseId;
    private final Long hearingId;
    private final ExaminationType examinationType;
    private final Long personId;
    private final String witnessName;
    private final String summary;
    private final LocalDate conductedOn;
    private final Long conductedBy;
    private final Instant createdAt;

    private ExaminationRecord(
            Long id, Long caseId, Long hearingId, ExaminationType examinationType, Long personId,
            String witnessName, String summary, LocalDate conductedOn, Long conductedBy,
            Instant createdAt) {
        if (caseId == null) {
            throw new ValidationException("An examination record must belong to a case");
        }
        if (examinationType == null) {
            throw new ValidationException("An examination type is required");
        }
        String name = optional(witnessName, NAME_MAX, "Witness name");
        if (examinationType == ExaminationType.WITNESS && name == null) {
            throw new ValidationException("A witness examination must name the witness");
        }
        if (examinationType == ExaminationType.PARTY && personId == null && name == null) {
            throw new ValidationException("A party examination must identify the person examined");
        }
        this.id = id;
        this.caseId = caseId;
        this.hearingId = hearingId;
        this.examinationType = examinationType;
        this.personId = personId;
        this.witnessName = name;
        this.summary = requireText(summary, "Summary", SUMMARY_MAX);
        this.conductedOn = requireDate(conductedOn, "Conducted-on date");
        this.conductedBy = conductedBy;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
    }

    public static ExaminationRecord record(
            Long caseId, Long hearingId, ExaminationType examinationType, Long personId,
            String witnessName, String summary, LocalDate conductedOn, Long actor) {
        return new ExaminationRecord(null, caseId, hearingId, examinationType, personId, witnessName,
                summary, conductedOn, actor, Instant.now());
    }

    public static ExaminationRecord rehydrate(
            Long id, Long caseId, Long hearingId, ExaminationType examinationType, Long personId,
            String witnessName, String summary, LocalDate conductedOn, Long conductedBy,
            Instant createdAt) {
        return new ExaminationRecord(id, caseId, hearingId, examinationType, personId, witnessName,
                summary, conductedOn, conductedBy, createdAt);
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

    public ExaminationType examinationType() {
        return examinationType;
    }

    public Long personId() {
        return personId;
    }

    public String witnessName() {
        return witnessName;
    }

    public String summary() {
        return summary;
    }

    public LocalDate conductedOn() {
        return conductedOn;
    }

    public Long conductedBy() {
        return conductedBy;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
