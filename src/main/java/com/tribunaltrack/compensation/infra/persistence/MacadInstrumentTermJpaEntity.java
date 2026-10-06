package com.tribunaltrack.compensation.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "macad_instrument_terms")
public class MacadInstrumentTermJpaEntity extends BaseEntity {

    @Column(name = "instrument_id", nullable = false)
    Long instrumentId;

    @Column(name = "sequence_no", nullable = false)
    int sequenceNo;

    @Column(name = "due_date", nullable = false)
    LocalDate dueDate;

    @Column(nullable = false, precision = 19, scale = 2)
    BigDecimal amount;

    @Column(length = 255)
    String description;
}
