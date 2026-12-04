package com.tribunaltrack.compensation.infra.persistence;
import com.tribunaltrack.shared.persistence.BaseEntity; import jakarta.persistence.*; import java.math.BigDecimal;
@Entity @Table(name="claimant_allocations") public class AllocationJpaEntity extends BaseEntity { @Column(name="award_id",nullable=false) Long awardId; @Column(name="claimant_person_id",nullable=false) Long claimantPersonId; @Column(name="released_amount",nullable=false,precision=19,scale=2) BigDecimal releasedAmount; @Column(name="protected_amount",nullable=false,precision=19,scale=2) BigDecimal protectedAmount; }
