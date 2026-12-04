package com.tribunaltrack.workflow.infra.persistence;
import com.tribunaltrack.shared.persistence.BaseEntity; import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="compliance_logs") public class ComplianceLogJpaEntity extends BaseEntity {
 @Column(name="case_id",nullable=false) Long caseId; @Column(nullable=false,length=60) String milestone; @Column(nullable=false,columnDefinition="text") String detail;
 @Column(name="delay_status",nullable=false,length=20) String delayStatus; @Column(name="recorded_at",nullable=false) Instant recordedAt;
}
