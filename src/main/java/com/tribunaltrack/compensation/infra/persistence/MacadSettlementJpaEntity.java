package com.tribunaltrack.compensation.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "macad_settlements")
public class MacadSettlementJpaEntity extends BaseEntity {

    @Column(name = "instrument_id", nullable = false)
    Long instrumentId;

    @Column(name = "case_id", nullable = false)
    Long caseId;

    @Column(name = "award_id", nullable = false)
    Long awardId;

    @Column(name = "settled_on", nullable = false)
    LocalDate settledOn;

    @Column(name = "total_scheduled", nullable = false, precision = 19, scale = 2)
    BigDecimal totalScheduled;

    @Column(name = "total_paid", nullable = false, precision = 19, scale = 2)
    BigDecimal totalPaid;

    @Column(length = 1000)
    String note;

    @Column(name = "recorded_by")
    Long recordedBy;
}
