package com.tribunaltrack.shared.exception;

/**
 * Document hash mismatch, malware-scan failure, or object-store failure (Blueprint §13).
 *
 * <p>Maps to HTTP 422 for a content-integrity violation (default) and HTTP 502
 * when an upstream storage/scan dependency failed.
 */
public class IntegrityException extends TribunalTrackException {

    public IntegrityException(String message) {
        super(422, "Integrity Violation", message);
    }

    public IntegrityException(String message, Throwable cause) {
        super(422, "Integrity Violation", message, cause);
    }

    /** Upstream storage/scan dependency failure → HTTP 502. */
    public static IntegrityException upstreamFailure(String message, Throwable cause) {
        return new IntegrityException(502, message, cause);
    }

    private IntegrityException(int status, String message, Throwable cause) {
        super(status, "Integrity Dependency Failure", message, cause);
    }
}
