package com.tribunaltrack.reference.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** JPA mapping for {@code road_classifications} (Blueprint §4; V10). */
@Entity
@Table(name = "road_classifications")
public class RoadClassificationJpaEntity extends BaseEntity {

    @Column(name = "code", nullable = false, length = 80)
    String code;

    @Column(name = "name", nullable = false, length = 120)
    String name;

    @Column(name = "sort_order", nullable = false)
    int sortOrder;
}
