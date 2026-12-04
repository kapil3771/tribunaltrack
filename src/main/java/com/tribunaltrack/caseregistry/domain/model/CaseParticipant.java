package com.tribunaltrack.caseregistry.domain.model;

import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.Objects;
import java.util.List;

/**
 * Explicit case-participant assignment (Patch E0 access-control policy).
 *
 * <p>Links an authenticated {@code user} to a {@code case} in a statutory
 * {@link ParticipantRole}. An {@code INSURER} link must reference the specific
 * insurance policy it applies to; an {@code SLSA} link must not. Revocation is a
 * lifecycle transition (stamps {@code revokedAt}) rather than a delete, so the
 * assignment history is preserved and re-activation creates a new row.
 *
 * <p>Framework-free.
 */
public final class CaseParticipant {

    private final Long id;
    private final Long caseId;
    private final Long userId;
    private final ParticipantRole role;
    private final Long insurancePolicyId;
    private final Long personId;
    private final VerificationStatus verificationStatus;
    private final Long assignedBy;
    private final Instant assignedAt;
    private Instant revokedAt;

    private CaseParticipant(
            Long id,
            Long caseId,
            Long userId,
            ParticipantRole role,
            Long insurancePolicyId,
            Long personId,
            VerificationStatus verificationStatus,
            Long assignedBy,
            Instant assignedAt,
            Instant revokedAt) {
        this.id = id;
        this.caseId = Objects.requireNonNull(caseId, "caseId");
        this.userId = Objects.requireNonNull(userId, "userId");
        this.role = Objects.requireNonNull(role, "role");
        this.insurancePolicyId = requirePolicy(role, insurancePolicyId);
        this.personId = personId;
        this.verificationStatus = Objects.requireNonNull(verificationStatus, "verificationStatus");
        this.assignedBy = assignedBy;
        this.assignedAt = Objects.requireNonNull(assignedAt, "assignedAt");
        this.revokedAt = revokedAt;
    }

    /** Creates a new active assignment. */
    public static CaseParticipant assign(
            Long caseId,
            Long userId,
            ParticipantRole role,
            Long insurancePolicyId,
            Long assignedBy,
            Instant assignedAt) {
        return assign(caseId, userId, role, insurancePolicyId, null, assignedBy, assignedAt);
    }

    /** Creates a new active assignment linked to a pre-registered stakeholder record. */
    public static CaseParticipant assign(
            Long caseId,
            Long userId,
            ParticipantRole role,
            Long insurancePolicyId,
            Long personId,
            Long assignedBy,
            Instant assignedAt) {
        return assign(caseId, userId, role, insurancePolicyId, personId,
                VerificationStatus.UNVERIFIED, assignedBy, assignedAt);
    }

    /** Creates a new active assignment with an explicit verification state. */
    public static CaseParticipant assign(
            Long caseId,
            Long userId,
            ParticipantRole role,
            Long insurancePolicyId,
            Long personId,
            VerificationStatus verificationStatus,
            Long assignedBy,
            Instant assignedAt) {
        return new CaseParticipant(
                null, caseId, userId, role, insurancePolicyId, personId,
                verificationStatus == null ? VerificationStatus.UNVERIFIED : verificationStatus,
                assignedBy, assignedAt, null);
    }

    /** Reconstitutes a persisted assignment. */
    public static CaseParticipant rehydrate(
            Long id,
            Long caseId,
            Long userId,
            ParticipantRole role,
            Long insurancePolicyId,
            Long assignedBy,
            Instant assignedAt,
            Instant revokedAt) {
        return rehydrate(id, caseId, userId, role, insurancePolicyId, null,
                VerificationStatus.UNVERIFIED, assignedBy, assignedAt, revokedAt);
    }

    /** Reconstitutes a persisted assignment including stakeholder-record association. */
    public static CaseParticipant rehydrate(
            Long id,
            Long caseId,
            Long userId,
            ParticipantRole role,
            Long insurancePolicyId,
            Long personId,
            VerificationStatus verificationStatus,
            Long assignedBy,
            Instant assignedAt,
            Instant revokedAt) {
        if (id == null) {
            throw new ValidationException("Persisted case participant requires an id");
        }
        return new CaseParticipant(
                id, caseId, userId, role, insurancePolicyId, personId,
                verificationStatus == null ? VerificationStatus.UNVERIFIED : verificationStatus,
                assignedBy, assignedAt, revokedAt);
    }

    private static Long requirePolicy(ParticipantRole role, Long insurancePolicyId) {
        if (role == ParticipantRole.INSURER && insurancePolicyId == null) {
            throw new ValidationException("An INSURER assignment must reference an insurance policy");
        }
        if (role != ParticipantRole.INSURER && insurancePolicyId != null) {
            throw new ValidationException(
                    "An " + role + " assignment is case-level and must not reference a policy");
        }
        return insurancePolicyId;
    }

    /** Revokes this assignment; idempotent rejection if already revoked. */
    public void revoke(Instant when) {
        if (revokedAt != null) {
            throw new ValidationException("Case participant assignment is already revoked");
        }
        this.revokedAt = Objects.requireNonNull(when, "when");
    }

    public boolean isActive() {
        return revokedAt == null;
    }

    /** Caller must hold the case write lock until the new assignment commits. */
    public static void requireOwnerSlotAvailable(List<CaseParticipant> links, ParticipantRole role) {
        if (role == ParticipantRole.OWNER && links.stream()
                .anyMatch(link -> link.isActive() && link.role() == ParticipantRole.OWNER)) {
            throw new ValidationException("This case already has an active Owner assignment. "
                    + "Authorized staff must review and revoke the existing assignment before replacing it. "
                    + "Legacy records are retained; additional Claimants are allowed.");
        }
    }

    public Long id() {
        return id;
    }

    public Long caseId() {
        return caseId;
    }

    public Long userId() {
        return userId;
    }

    public ParticipantRole role() {
        return role;
    }

    public Long insurancePolicyId() {
        return insurancePolicyId;
    }

    public Long personId() {
        return personId;
    }

    public VerificationStatus verificationStatus() {
        return verificationStatus;
    }

    public Long assignedBy() {
        return assignedBy;
    }

    public Instant assignedAt() {
        return assignedAt;
    }

    public Instant revokedAt() {
        return revokedAt;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof CaseParticipant that && id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id == null ? System.identityHashCode(this) : id.hashCode();
    }

    @Override
    public String toString() {
        return "CaseParticipant[" + (id == null ? "new" : id) + ", case=" + caseId
                + ", user=" + userId + ", role=" + role + ", policy=" + insurancePolicyId + "]";
    }
}
