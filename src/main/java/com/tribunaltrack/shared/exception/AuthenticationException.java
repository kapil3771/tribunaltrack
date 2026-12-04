package com.tribunaltrack.shared.exception;

/**
 * Token or credential authentication failure → HTTP 401 (Blueprint §13).
 *
 * <p>Messages must not leak credential/account existence details.
 */
public class AuthenticationException extends TribunalTrackException {

    public AuthenticationException(String message) {
        super(401, "Authentication Failed", message);
    }
}
