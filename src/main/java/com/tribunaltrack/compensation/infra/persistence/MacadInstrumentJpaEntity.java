package com.tribunaltrack.compensation.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "macad_instruments")
public class MacadInstrumentJpaEntity extends BaseEntity {

    @Column(name = "case_id", nullable = false)
    Long caseId;

    @Column(name = "award_id", nullable = false)
    Long awardId;

    @Column(name = "order_reference", nullable = false, length = 500)
    String orderReference;

    @Column(nullable = false, length = 120)
    String instrument;

    @Column(name = "principal_amount", nullable = false, precision = 19, scale = 2)
    BigDecimal principalAmount;

    @Column(name = "opened_on")
    LocalDate openedOn;
}
