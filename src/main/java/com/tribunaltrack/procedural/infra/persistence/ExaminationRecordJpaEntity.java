package com.tribunaltrack.procedural.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "examination_records")
public class ExaminationRecordJpaEntity extends BaseEntity {

    @Column(name = "case_id", nullable = false)
    Long caseId;

    @Column(name = "hearing_id")
    Long hearingId;

    @Column(name = "examination_type", nullable = false, length = 20)
    String examinationType;

    @Column(name = "person_id")
    Long personId;

    @Column(name = "witness_name", length = 200)
    String witnessName;

    @Column(nullable = false, length = 4000)
    String summary;

    @Column(name = "conducted_on", nullable = false)
    LocalDate conductedOn;

    @Column(name = "conducted_by")
    Long conductedBy;
}
