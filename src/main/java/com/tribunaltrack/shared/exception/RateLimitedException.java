package com.tribunaltrack.shared.exception;

/**
 * A caller exceeded a configured request/attempt rate → HTTP 429 (SEC-005).
 *
 * <p>The message is intentionally generic so a client (or attacker) cannot use
 * the response to distinguish a real account from a non-existent one.
 */
public class RateLimitedException extends TribunalTrackException {

    public RateLimitedException(String message) {
        super(429, "Too Many Requests", message);
    }
}
