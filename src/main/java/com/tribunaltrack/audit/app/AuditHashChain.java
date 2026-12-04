package com.tribunaltrack.audit.app;

import com.tribunaltrack.audit.domain.model.AuditLog;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * SHA-256 hash chain over the audit trail (Blueprint §9 hash-chaining).
 *
 * <p>The digest is computed over a canonical, length-prefixed encoding of the
 * complete record content in a fixed field order. It never relies on
 * {@code toString()}, map iteration order, or JSON serialisation, so the same
 * logical record always produces the same hash and the chain is independently
 * verifiable.
 */
@Service
public class AuditHashChain {

    private static final String CHAIN_VERSION = "audit-v1";

    /** Seals an append-positioned record by computing and attaching its hash. */
    public AuditLog seal(AuditLog unsealed) {
        return unsealed.sealedWith(compute(unsealed));
    }

    /** Deterministic SHA-256 (lowercase hex) of the record content. */
    public String compute(AuditLog log) {
        StringBuilder canonical = new StringBuilder(CHAIN_VERSION);
        append(canonical, log.previousHash());
        append(canonical, log.id().toString());
        append(canonical, log.userId() == null ? null : log.userId().toString());
        append(canonical, Long.toString(log.timestamp().getEpochSecond()));
        append(canonical, Integer.toString(log.timestamp().getNano()));
        append(canonical, log.subject().tableName());
        append(canonical, log.subject().recordId());
        append(canonical, log.action());
        append(canonical, log.outcome().name());
        append(canonical, log.beforeValueJson());
        append(canonical, log.afterValueJson());
        append(canonical, log.errorCode());
        append(canonical, log.errorMessage());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
            return toHex(digest);
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 is required but unavailable", unavailable);
        }
    }

    /**
     * Verifies chain integrity for a trail ordered oldest-first: every record's
     * stored hash must match its recomputed content and its {@code previousHash}
     * must equal the preceding record's hash (with a null genesis link).
     */
    public boolean verify(List<AuditLog> chain) {
        String expectedPrevious = null;
        for (AuditLog log : chain) {
            if (!Objects.equals(expectedPrevious, log.previousHash())) {
                return false;
            }
            if (!Objects.equals(log.hash(), compute(log))) {
                return false;
            }
            expectedPrevious = log.hash();
        }
        return true;
    }

    private static void append(StringBuilder canonical, String value) {
        canonical.append(value == null ? "-1:" : value.length() + ":" + value).append('|');
    }

    private static String toHex(byte[] digest) {
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
        }
        return hex.toString();
    }
}
