package com.tribunaltrack.reference.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** JPA mapping for {@code direction_catalogue} (Blueprint §4; V10). */
@Entity
@Table(name = "direction_catalogue")
public class DirectionCatalogueJpaEntity extends BaseEntity {

    @Column(name = "code", nullable = false, length = 80)
    String code;

    @Column(name = "item_label", nullable = false, length = 5)
    String itemLabel;

    @Column(name = "defaulting_party", nullable = false, length = 150)
    String defaultingParty;

    @Column(name = "document_sought", nullable = false)
    String documentSought;

    @Column(name = "sort_order", nullable = false)
    int sortOrder;
}
