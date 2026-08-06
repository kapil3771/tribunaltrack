package com.tribunaltrack.workflow.infra.persistence;
import com.tribunaltrack.shared.persistence.BaseEntity; import jakarta.persistence.*; import java.time.Instant; import java.time.LocalDate;
@Entity @Table(name="extension_requests") public class ExtensionRequestJpaEntity extends BaseEntity {
 @Column(name="case_id",nullable=false) Long caseId; @Column(name="deadline_id",nullable=false) Long deadlineId; @Column(nullable=false,length=60) String milestone;
 @Column(name="requested_date",nullable=false) LocalDate requestedDate; @Column(nullable=false,columnDefinition="text") String justification; @Column(name="requested_by",nullable=false) Long requestedBy; @Column(name="requested_at",nullable=false) Instant requestedAt;
 @Column(nullable=false,length=20) String status; @Column(name="decision_reason",columnDefinition="text") String decisionReason; @Column(name="decided_by") Long decidedBy; @Column(name="decided_at") Instant decidedAt;
}
