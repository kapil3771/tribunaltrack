package com.tribunaltrack.compensation.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity @Table(name="compensation_computations")
public class CompensationJpaEntity extends BaseEntity {
    @Column(name="case_id",nullable=false) Long caseId;
    @Column(name="victim_person_id",nullable=false) Long victimPersonId;
    @Column(name="case_type",nullable=false,length=20) String caseType;
    @Column(name="items_json",nullable=false,columnDefinition="text") String itemsJson;
    @Column(name="total_amount",nullable=false,precision=19,scale=2) BigDecimal totalAmount;
    @Column(name="calculated_at",nullable=false) Instant calculatedAt;
    @Column(nullable=false) boolean finalized;
    @Column(name="scenario_name",length=120) String scenarioName;
    @Column(name="scenario_revision",nullable=false) int scenarioRevision = 1;
    @Column(name="previous_computation_id") Long previousComputationId;
    @Column(name="input_basis_json",columnDefinition="text") String inputBasisJson;
}
