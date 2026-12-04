package com.tribunaltrack.reference.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** JPA mapping for {@code offence_sections} (Blueprint §4; V10). */
@Entity
@Table(name = "offence_sections")
public class OffenceSectionJpaEntity extends BaseEntity {

    @Column(name = "code", nullable = false, length = 80)
    String code;

    @Column(name = "statute", nullable = false, length = 120)
    String statute;

    @Column(name = "item_label", nullable = false, length = 10)
    String itemLabel;

    @Column(name = "section_reference", nullable = false, length = 120)
    String sectionReference;

    /** Nullable for the two printed "Any other offence" rows (DD §80.1). */
    @Column(name = "offence_description")
    String offenceDescription;

    @Column(name = "sort_order", nullable = false)
    int sortOrder;
}
