package com.tribunaltrack.shared.exception;

/**
 * RBAC or record-scope authorization denied → HTTP 403 (Blueprint §13).
 */
public class AuthorizationException extends TribunalTrackException {

    public AuthorizationException(String message) {
        super(403, "Access Denied", message);
    }
}
