package com.tribunaltrack.compensation.infra.persistence;
import com.tribunaltrack.shared.persistence.BaseEntity; import jakarta.persistence.*; import java.math.BigDecimal;
@Entity @Table(name="macad_schemes") public class MacadJpaEntity extends BaseEntity { @Column(name="award_id",nullable=false,unique=true) Long awardId; @Column(name="protected_amount",nullable=false,precision=19,scale=2) BigDecimal protectedAmount; @Column(nullable=false,length=80) String instrument; @Column(name="configured_by",nullable=false) Long configuredBy; }
