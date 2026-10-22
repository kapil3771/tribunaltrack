package com.tribunaltrack.caseregistry.domain.model;

import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Objects;
import java.util.List;

/**
 * Association linking a {@link Person} to a {@link Case} in a specific
 * {@link StakeholderRole} (Blueprint §4 {@code case_stakeholders} (case_id,
 * person_id, role) — the M:N junction that "fixes IS missing junction").
 *
 * <p>Immutable value: the identity of a stakeholder link <em>is</em> the triple
 * (case, person, role). Re-roling a person is modelled as removing one link and
 * adding another, never mutating a link in place. Framework-free.
 */
public final class CaseStakeholder {

    private final Long caseId;
    private final Long personId;
    private final StakeholderRole role;

    private CaseStakeholder(Long caseId, Long personId, StakeholderRole role) {
        this.caseId = Objects.requireNonNull(caseId, "caseId");
        this.personId = Objects.requireNonNull(personId, "personId");
        this.role = Objects.requireNonNull(role, "role");
    }

    public static CaseStakeholder of(Long caseId, Long personId, StakeholderRole role) {
        if (caseId == null || personId == null) {
            throw new ValidationException("A stakeholder link requires both a case and a person");
        }
        return new CaseStakeholder(caseId, personId, role);
    }

    public Long caseId() {
        return caseId;
    }

    public Long personId() {
        return personId;
    }

    public StakeholderRole role() {
        return role;
    }

    /** Legacy duplicate records remain intact and require explicit staff review. */
    public static void requireUnambiguousOwner(List<CaseStakeholder> stakeholders) {
        if (stakeholders.stream().filter(link -> link.role() == StakeholderRole.OWNER).count() > 1) {
            throw new ValidationException("This case has multiple existing Owner records. "
                    + "Ask the investigating officer or registry to review the discrepancy before "
                    + "assigning or activating an Owner account. Existing records have been retained.");
        }
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof CaseStakeholder that
                && caseId.equals(that.caseId)
                && personId.equals(that.personId)
                && role == that.role;
    }

    @Override
    public int hashCode() {
        return Objects.hash(caseId, personId, role);
    }

    @Override
    public String toString() {
        return "CaseStakeholder[case=" + caseId + ", person=" + personId + ", role=" + role + "]";
    }
}
