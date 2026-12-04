package com.tribunaltrack.shared.exception;

/**
 * Attempt to re-submit or mutate a locked statutory form → HTTP 409 (Blueprint §13).
 */
public class FormLockedException extends DomainException {

    public FormLockedException(String message) {
        super(409, "Form Locked", message);
    }
}
