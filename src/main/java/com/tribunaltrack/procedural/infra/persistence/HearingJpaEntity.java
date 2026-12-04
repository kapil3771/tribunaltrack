package com.tribunaltrack.procedural.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "hearings")
public class HearingJpaEntity extends BaseEntity {

    @Column(name = "case_id", nullable = false)
    Long caseId;

    @Column(nullable = false, length = 20)
    String status;

    @Column(nullable = false, length = 40)
    String purpose;

    @Column(name = "scheduled_date", nullable = false)
    LocalDate scheduledDate;

    @Column(name = "scheduled_time", length = 10)
    String scheduledTime;

    @Column(length = 200)
    String location;

    @Column(name = "outcome_notes", length = 2000)
    String outcomeNotes;

    @Column(name = "held_on")
    LocalDate heldOn;

    @Column(name = "adjournment_reason", length = 1000)
    String adjournmentReason;

    @Column(name = "next_hearing_date")
    LocalDate nextHearingDate;

    @Column(name = "recorded_by")
    Long recordedBy;
}
