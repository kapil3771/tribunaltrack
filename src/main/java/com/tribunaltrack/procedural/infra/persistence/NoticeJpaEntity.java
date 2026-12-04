package com.tribunaltrack.procedural.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "notices")
public class NoticeJpaEntity extends BaseEntity {

    @Column(name = "case_id", nullable = false)
    Long caseId;

    @Column(name = "hearing_id")
    Long hearingId;

    @Column(name = "order_id")
    Long orderId;

    @Column(name = "notice_type", nullable = false, length = 40)
    String noticeType;

    @Column(nullable = false, length = 300)
    String addressee;

    @Column(name = "service_method", nullable = false, length = 30)
    String serviceMethod;

    @Column(nullable = false, length = 20)
    String status;

    @Column(name = "issued_date")
    LocalDate issuedDate;

    @Column(name = "served_date")
    LocalDate servedDate;

    @Column(name = "acknowledgement_date")
    LocalDate acknowledgementDate;

    @Column(name = "proof_reference", length = 500)
    String proofReference;

    @Column(name = "acknowledgement_reference", length = 500)
    String acknowledgementReference;

    @Column(name = "failure_reason", length = 500)
    String failureReason;

    @Column(length = 1000)
    String remarks;

    @Column(name = "recorded_by")
    Long recordedBy;
}
