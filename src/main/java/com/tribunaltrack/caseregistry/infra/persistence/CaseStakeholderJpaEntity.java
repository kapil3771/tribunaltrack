package com.tribunaltrack.caseregistry.infra.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.Instant;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * JPA row mapping for the {@code case_stakeholders} junction table (Blueprint §4,
 * M:N linking cases → persons in a specific role; composite PK (case_id, person_id,
 * role)). Immutable junction: the role is part of the identity, so re-roling is
 * modelled as delete + insert rather than UPDATE.
 *
 * <p>Does not extend {@code BaseEntity}: a junction keyed by its natural triple has
 * no surrogate id or optimistic-lock version. Creation audit columns are populated
 * by {@link AuditingEntityListener}; the row is never updated in place.
 */
@Entity
@Table(name = "case_stakeholders")
@IdClass(CaseStakeholderId.class)
@EntityListeners(AuditingEntityListener.class)
public class CaseStakeholderJpaEntity {

    @Id
    @Column(name = "case_id", nullable = false)
    private Long caseId;

    @Id
    @Column(name = "person_id", nullable = false)
    private Long personId;

    @Id
    @Column(name = "role", nullable = false, length = 30)
    private String role;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private String createdBy;

    public CaseStakeholderJpaEntity() {
        // JPA + persistence mapper (populated via setters)
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Long getCaseId() {
        return caseId;
    }

    public void setCaseId(Long caseId) {
        this.caseId = caseId;
    }

    public Long getPersonId() {
        return personId;
    }

    public void setPersonId(Long personId) {
        this.personId = personId;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
}
