package com.tribunaltrack.procedural.domain.model;

import static com.tribunaltrack.procedural.domain.model.ProceduralValidation.optional;
import static com.tribunaltrack.procedural.domain.model.ProceduralValidation.requireDate;
import static com.tribunaltrack.procedural.domain.model.ProceduralValidation.requireText;

import com.tribunaltrack.procedural.domain.vo.EvidenceType;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A record of evidence placed on the case file (PROC-005). Physical or
 * documentary evidence is captured with an optional exhibit mark and an optional
 * link to a stored document; a physical exhibit need not have a document id.
 */
public final class EvidenceRecord {

    private static final int TITLE_MAX = 300;
    private static final int DESCRIPTION_MAX = 2000;
    private static final int EXHIBIT_MAX = 60;
    private static final int SOURCE_MAX = 300;

    private final Long id;
    private final Long caseId;
    private final Long hearingId;
    private final EvidenceType evidenceType;
    private final String title;
    private final String description;
    private final String exhibitMark;
    private final String source;
    private final Long referenceDocumentId;
    private final LocalDate recordedOn;
    private final Long recordedBy;
    private final Instant createdAt;

    private EvidenceRecord(
            Long id, Long caseId, Long hearingId, EvidenceType evidenceType, String title,
            String description, String exhibitMark, String source, Long referenceDocumentId,
            LocalDate recordedOn, Long recordedBy, Instant createdAt) {
        if (caseId == null) {
            throw new ValidationException("An evidence record must belong to a case");
        }
        if (evidenceType == null) {
            throw new ValidationException("An evidence type is required");
        }
        this.id = id;
        this.caseId = caseId;
        this.hearingId = hearingId;
        this.evidenceType = evidenceType;
        this.title = requireText(title, "Title", TITLE_MAX);
        this.description = optional(description, DESCRIPTION_MAX, "Description");
        this.exhibitMark = optional(exhibitMark, EXHIBIT_MAX, "Exhibit mark");
        this.source = optional(source, SOURCE_MAX, "Source");
        this.referenceDocumentId = referenceDocumentId;
        this.recordedOn = requireDate(recordedOn, "Recorded-on date");
        this.recordedBy = recordedBy;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
    }

    public static EvidenceRecord record(
            Long caseId, Long hearingId, EvidenceType evidenceType, String title, String description,
            String exhibitMark, String source, Long referenceDocumentId, LocalDate recordedOn, Long actor) {
        return new EvidenceRecord(null, caseId, hearingId, evidenceType, title, description,
                exhibitMark, source, referenceDocumentId, recordedOn, actor, Instant.now());
    }

    public static EvidenceRecord rehydrate(
            Long id, Long caseId, Long hearingId, EvidenceType evidenceType, String title,
            String description, String exhibitMark, String source, Long referenceDocumentId,
            LocalDate recordedOn, Long recordedBy, Instant createdAt) {
        return new EvidenceRecord(id, caseId, hearingId, evidenceType, title, description,
                exhibitMark, source, referenceDocumentId, recordedOn, recordedBy, createdAt);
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

    public EvidenceType evidenceType() {
        return evidenceType;
    }

    public String title() {
        return title;
    }

    public String description() {
        return description;
    }

    public String exhibitMark() {
        return exhibitMark;
    }

    public String source() {
        return source;
    }

    public Long referenceDocumentId() {
        return referenceDocumentId;
    }

    public LocalDate recordedOn() {
        return recordedOn;
    }

    public Long recordedBy() {
        return recordedBy;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
