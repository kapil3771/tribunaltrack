package com.tribunaltrack.procedural.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "evidence_records")
public class EvidenceRecordJpaEntity extends BaseEntity {

    @Column(name = "case_id", nullable = false)
    Long caseId;

    @Column(name = "hearing_id")
    Long hearingId;

    @Column(name = "evidence_type", nullable = false, length = 30)
    String evidenceType;

    @Column(nullable = false, length = 300)
    String title;

    @Column(length = 2000)
    String description;

    @Column(name = "exhibit_mark", length = 60)
    String exhibitMark;

    @Column(length = 300)
    String source;

    @Column(name = "reference_document_id")
    Long referenceDocumentId;

    @Column(name = "recorded_on", nullable = false)
    LocalDate recordedOn;

    @Column(name = "recorded_by")
    Long recordedBy;
}
