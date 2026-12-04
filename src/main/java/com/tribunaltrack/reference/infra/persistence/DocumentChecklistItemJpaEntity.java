package com.tribunaltrack.reference.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** JPA mapping for {@code document_checklist_items} (Blueprint §4; V10). */
@Entity
@Table(name = "document_checklist_items")
public class DocumentChecklistItemJpaEntity extends BaseEntity {

    @Column(name = "code", nullable = false, length = 80)
    String code;

    @Column(name = "item_label", nullable = false, length = 5)
    String itemLabel;

    @Column(name = "grouping", nullable = false, length = 40)
    String grouping;

    @Column(name = "document_name", nullable = false)
    String documentName;

    @Column(name = "sort_order", nullable = false)
    int sortOrder;
}
