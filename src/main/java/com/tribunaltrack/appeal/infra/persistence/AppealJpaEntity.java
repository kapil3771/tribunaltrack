package com.tribunaltrack.appeal.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "appeals")
public class AppealJpaEntity extends BaseEntity {

    @Column(name = "case_id", nullable = false)
    Long caseId;

    @Column(name = "award_id")
    Long awardId;

    @Column(nullable = false, length = 30)
    String forum;

    @Column(name = "appeal_number", nullable = false, length = 120)
    String appealNumber;

    @Column(name = "filed_on", nullable = false)
    LocalDate filedOn;

    @Column(nullable = false, length = 300)
    String appellant;

    @Column(length = 300)
    String respondent;

    @Column(nullable = false, length = 20)
    String status;

    @Column(name = "stay_granted_on")
    LocalDate stayGrantedOn;

    @Column(name = "stay_lifted_on")
    LocalDate stayLiftedOn;

    @Column(name = "stay_order_reference", length = 500)
    String stayOrderReference;

    @Column(name = "stay_modification_note", length = 1000)
    String stayModificationNote;

    @Column(name = "disposal_date")
    LocalDate disposalDate;

    @Column(name = "disposal_outcome", length = 2000)
    String disposalOutcome;

    @Column(name = "remand_order_reference", length = 500)
    String remandOrderReference;

    @Column(name = "recorded_by")
    Long recordedBy;
}
