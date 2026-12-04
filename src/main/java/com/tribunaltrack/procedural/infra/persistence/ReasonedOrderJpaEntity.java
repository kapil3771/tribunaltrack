package com.tribunaltrack.procedural.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "reasoned_orders")
public class ReasonedOrderJpaEntity extends BaseEntity {

    @Column(name = "case_id", nullable = false)
    Long caseId;

    @Column(name = "hearing_id")
    Long hearingId;

    @Column(name = "order_type", nullable = false, length = 20)
    String orderType;

    @Column(name = "order_number", length = 120)
    String orderNumber;

    @Column(nullable = false, length = 300)
    String title;

    @Column(name = "order_date", nullable = false)
    LocalDate orderDate;

    @Column(name = "pronounced_date")
    LocalDate pronouncedDate;

    @Column(name = "pronounced_by", length = 200)
    String pronouncedBy;

    @Column(name = "reasoned_text", nullable = false, length = 8000)
    String reasonedText;

    @Column(nullable = false, length = 32)
    String status;

    @Column(name = "certified_copy_document_id")
    Long certifiedCopyDocumentId;

    @Column(name = "recorded_by")
    Long recordedBy;
}
