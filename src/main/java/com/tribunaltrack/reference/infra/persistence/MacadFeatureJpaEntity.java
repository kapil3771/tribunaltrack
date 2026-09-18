package com.tribunaltrack.reference.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** JPA mapping for {@code macad_features} (Blueprint §4; V10). */
@Entity
@Table(name = "macad_features")
public class MacadFeatureJpaEntity extends BaseEntity {

    @Column(name = "code", nullable = false, length = 80)
    String code;

    @Column(name = "item_no", nullable = false)
    int itemNo;

    @Column(name = "scheme_feature", nullable = false, length = 80)
    String schemeFeature;

    @Column(name = "particulars_details", nullable = false)
    String particularsDetails;

    @Column(name = "sort_order", nullable = false)
    int sortOrder;
}
