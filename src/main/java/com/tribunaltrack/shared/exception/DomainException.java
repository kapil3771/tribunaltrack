package com.tribunaltrack.shared.exception;

/**
 * Invariant / business-rule violation → HTTP 422 (Blueprint §13).
 *
 * <p>Base for more specific domain failures ({@link WorkflowGateException},
 * {@link FormLockedException}, {@link ValidationException}) which override the
 * status while remaining part of the {@code DomainException} subtree.
 */
public class DomainException extends TribunalTrackException {

    public DomainException(String message) {
        super(422, "Business Rule Violation", message);
    }

    protected DomainException(int status, String title, String message) {
        super(status, title, message);
    }
}
