package com.tribunaltrack.identity.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * JPA row mapping for the {@code permissions} table (Blueprint §4). Persistence
 * adapter type — distinct from the framework-free
 * {@link com.tribunaltrack.identity.domain.model.Permission} aggregate, which it
 * is mapped to/from in {@link com.tribunaltrack.identity.infra.persistence.mapper.PermissionPersistenceMapper}.
 */
@Entity
@Table(name = "permissions")
public class PermissionJpaEntity extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 64)
    private String code;

    @Column(name = "description", length = 255)
    private String description;

    protected PermissionJpaEntity() {
        // JPA
    }

    public PermissionJpaEntity(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
