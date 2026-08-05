package com.tribunaltrack.caseregistry.infra.persistence;

import java.io.Serializable;
import java.util.Objects;

/**
 * Composite-key class for {@link CaseStakeholderJpaEntity} — the (case_id,
 * person_id, role) natural key of the {@code case_stakeholders} junction
 * (Blueprint §4). Required by JPA {@code @IdClass}; value semantics on all three
 * components.
 */
public class CaseStakeholderId implements Serializable {

    private Long caseId;
    private Long personId;
    private String role;

    public CaseStakeholderId() {
    }

    public CaseStakeholderId(Long caseId, Long personId, String role) {
        this.caseId = caseId;
        this.personId = personId;
        this.role = role;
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

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof CaseStakeholderId that
                && Objects.equals(caseId, that.caseId)
                && Objects.equals(personId, that.personId)
                && Objects.equals(role, that.role);
    }

    @Override
    public int hashCode() {
        return Objects.hash(caseId, personId, role);
    }
}
