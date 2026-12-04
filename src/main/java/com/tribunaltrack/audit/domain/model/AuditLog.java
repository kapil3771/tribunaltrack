package com.tribunaltrack.audit.domain.model;

import com.tribunaltrack.audit.domain.vo.AuditOutcome;
import com.tribunaltrack.audit.domain.vo.AuditSubject;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Immutable audit record (Blueprint §2/§4/§9): the aggregate this context owns.
 *
 * <p><strong>Append-only by design.</strong> The domain API offers no update,
 * delete, or lifecycle method; a persisted row is never modified. Only two
 * construction helpers exist ({@link #withChainPosition} and
 * {@link #sealedWith}), and {@code AuditHashChain} uses them exactly once, to
 * position a new record on the chain before the insert.
 *
 * <p>{@code hash} is {@code null} only between construction and sealing; the
 * repository port accepts unsealed records and persists the sealed result.
 *
 * <p>{@code previousHash} is {@code null} for exactly one row: the genesis row.
 */
public record AuditLog(UUID id, Long userId, Instant timestamp, AuditSubject subject, String action,
        AuditOutcome outcome, String beforeValueJson, String afterValueJson, String errorCode, String errorMessage,
        String previousHash, String hash) {

    private static final int MAX_ACTION_LENGTH = 120;
    private static final int MAX_ERROR_CODE_LENGTH = 120;
    private static final Pattern HASH = Pattern.compile("^[a-f0-9]{64}$");

    public AuditLog {
        if (id == null) {
            throw new ValidationException("Audit id is required");
        }
        if (timestamp == null) {
            throw new ValidationException("Audit timestamp is required");
        }
        if (subject == null) {
            throw new ValidationException("Audit subject is required");
        }
        if (action == null || action.isBlank() || action.length() > MAX_ACTION_LENGTH) {
            throw new ValidationException("Audit action is required and must not exceed " + MAX_ACTION_LENGTH + " characters");
        }
        if (outcome == null) {
            throw new ValidationException("Audit outcome is required");
        }
        if (errorCode != null && errorCode.length() > MAX_ERROR_CODE_LENGTH) {
            throw new ValidationException("Audit error code must not exceed " + MAX_ERROR_CODE_LENGTH + " characters");
        }
        if (previousHash != null && !HASH.matcher(previousHash).matches()) {
            throw new ValidationException("Audit previous hash must be a lowercase SHA-256 hex digest");
        }
        if (hash != null && !HASH.matcher(hash).matches()) {
            throw new ValidationException("Audit hash must be a lowercase SHA-256 hex digest");
        }
    }

    /** A new record positioned on the chain but not yet sealed. */
    public static AuditLog unsealed(AuditSubject subject, String action, AuditOutcome outcome, Long userId,
            Instant timestamp, String beforeValueJson, String afterValueJson, String errorCode, String errorMessage) {
        return new AuditLog(UUID.randomUUID(), userId, timestamp, subject, action, outcome, beforeValueJson,
                afterValueJson, errorCode, errorMessage, null, null);
    }

    /**
     * Positions this record on the chain immediately before sealing. Called only
     * by the append adapter under the chain lock, never on a persisted row.
     */
    public AuditLog withChainPosition(String previousHash, Instant sealedTimestamp) {
        return new AuditLog(id, userId, sealedTimestamp, subject, action, outcome, beforeValueJson, afterValueJson,
                errorCode, errorMessage, previousHash, hash);
    }

    /** Returns the sealed copy carrying the computed hash. */
    public AuditLog sealedWith(String computedHash) {
        return new AuditLog(id, userId, timestamp, subject, action, outcome, beforeValueJson, afterValueJson, errorCode,
                errorMessage, previousHash, computedHash);
    }

    /** Whether this record is the first link of the chain. */
    public boolean isGenesis() {
        return previousHash == null;
    }
}
