package com.tribunaltrack.caseregistry.domain.model;

import com.tribunaltrack.caseregistry.domain.vo.ActivationStatus;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.Objects;

/**
 * A staff-issued, single-use activation code that lets a pre-registered
 * stakeholder establish credentials for the intended OWNER/CLAIMANT account.
 *
 * <p>Only the SHA-256 hash of the code is retained. The record tracks expiry,
 * failed attempts and a terminal status so a leaked or stale code cannot be
 * replayed indefinitely.
 */
public final class StakeholderActivation {

    private final Long id;
    private final Long caseId;
    private final Long personId;
    private final ParticipantRole participantRole;
    private final String username;
    private final String tokenHash;
    private ActivationStatus status;
    private int attempts;
    private final int maxAttempts;
    private final Instant expiresAt;
    private Instant consumedAt;
    private Long consumedUserId;
    private final Long createdBy;

    private StakeholderActivation(Long id, Long caseId, Long personId, ParticipantRole participantRole,
            String username, String tokenHash, ActivationStatus status, int attempts, int maxAttempts,
            Instant expiresAt, Instant consumedAt, Long consumedUserId, Long createdBy) {
        this.id = id;
        this.caseId = Objects.requireNonNull(caseId, "caseId");
        this.personId = Objects.requireNonNull(personId, "personId");
        this.participantRole = Objects.requireNonNull(participantRole, "participantRole");
        this.username = Objects.requireNonNull(username, "username");
        this.tokenHash = Objects.requireNonNull(tokenHash, "tokenHash");
        this.status = Objects.requireNonNull(status, "status");
        this.attempts = attempts;
        this.maxAttempts = maxAttempts;
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        this.consumedAt = consumedAt;
        this.consumedUserId = consumedUserId;
        this.createdBy = createdBy;
    }

    public static StakeholderActivation issue(Long caseId, Long personId, ParticipantRole role,
            String username, String tokenHash, Instant expiresAt, int maxAttempts, Long createdBy) {
        return new StakeholderActivation(null, caseId, personId, role, username, tokenHash,
                ActivationStatus.PENDING, 0, maxAttempts, expiresAt, null, null, createdBy);
    }

    public static StakeholderActivation rehydrate(Long id, Long caseId, Long personId,
            ParticipantRole role, String username, String tokenHash, ActivationStatus status,
            int attempts, int maxAttempts, Instant expiresAt, Instant consumedAt,
            Long consumedUserId, Long createdBy) {
        if (id == null) {
            throw new ValidationException("Persisted stakeholder activation requires an id");
        }
        return new StakeholderActivation(id, caseId, personId, role, username, tokenHash, status,
                attempts, maxAttempts, expiresAt, consumedAt, consumedUserId, createdBy);
    }

    public boolean isPending() {
        return status == ActivationStatus.PENDING;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    /** Records a failed attempt; the code is revoked once the budget is exhausted. */
    public void registerFailure() {
        attempts += 1;
        if (attempts >= maxAttempts) {
            status = ActivationStatus.REVOKED;
        }
    }

    public void expire() {
        this.status = ActivationStatus.EXPIRED;
    }

    /** Marks the code used and binds it to the account it created. */
    public void consume(Long userId, Instant when) {
        if (status != ActivationStatus.PENDING) {
            throw new ValidationException("Activation code is no longer valid");
        }
        this.status = ActivationStatus.CONSUMED;
        this.consumedAt = Objects.requireNonNull(when, "when");
        this.consumedUserId = Objects.requireNonNull(userId, "userId");
    }

    public Long id() {
        return id;
    }

    public Long caseId() {
        return caseId;
    }

    public Long personId() {
        return personId;
    }

    public ParticipantRole participantRole() {
        return participantRole;
    }

    public String username() {
        return username;
    }

    public String tokenHash() {
        return tokenHash;
    }

    public ActivationStatus status() {
        return status;
    }

    public int attempts() {
        return attempts;
    }

    public int maxAttempts() {
        return maxAttempts;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public Instant consumedAt() {
        return consumedAt;
    }

    public Long consumedUserId() {
        return consumedUserId;
    }

    public Long createdBy() {
        return createdBy;
    }
}
