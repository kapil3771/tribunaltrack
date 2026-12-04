package com.tribunaltrack.postaward.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "post_award_obligations")
public class PostAwardObligationJpaEntity extends BaseEntity {

    @Column(name = "case_id", nullable = false)
    Long caseId;

    @Column(name = "award_id")
    Long awardId;

    @Column(nullable = false, length = 60)
    String category;

    @Column(name = "responsible_party", nullable = false, length = 40)
    String responsibleParty;

    @Column(nullable = false, length = 200)
    String recipient;

    @Column(name = "due_date")
    LocalDate dueDate;

    @Column(name = "due_date_source", length = 200)
    String dueDateSource;

    @Column(nullable = false, length = 20)
    String status;

    @Column(name = "submitted_at")
    LocalDate submittedAt;

    @Column(name = "completed_at")
    LocalDate completedAt;

    @Column(name = "evidence_reference", length = 500)
    String evidenceReference;

    @Column(length = 1000)
    String outcome;

    @Column(name = "cancellation_reason", length = 500)
    String cancellationReason;

    @Column(name = "last_updated_by")
    Long lastUpdatedBy;
}
