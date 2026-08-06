package com.tribunaltrack.workflow.infra.persistence;
import com.tribunaltrack.shared.persistence.BaseEntity; import jakarta.persistence.*; import java.time.LocalDate;
@Entity @Table(name="statutory_deadlines") public class StatutoryDeadlineJpaEntity extends BaseEntity {
 @Column(name="case_id",nullable=false) Long caseId; @Column(nullable=false,length=60) String milestone; @Column(nullable=false,length=30) String basis;
 @Column(name="legal_reference",nullable=false,length=100) String legalReference; @Column(name="original_due_date",nullable=false) LocalDate originalDueDate;
 @Column(name="due_date",nullable=false) LocalDate dueDate; @Column(name="actual_date") LocalDate actualDate; @Column(name="delay_status",nullable=false,length=20) String delayStatus;
}
