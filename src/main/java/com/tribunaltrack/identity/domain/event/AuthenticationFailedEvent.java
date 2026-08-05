package com.tribunaltrack.identity.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/**
 * Published on a failed authentication attempt (Blueprint §9 audit captures
 * failures). Carries only the attempted username — never credentials.
 */
public final class AuthenticationFailedEvent extends DomainEvent {

    private final String attemptedUsername;
    private final String reason;

    public AuthenticationFailedEvent(String attemptedUsername, String reason) {
        this.attemptedUsername = attemptedUsername;
        this.reason = reason;
    }

    public String attemptedUsername() {
        return attemptedUsername;
    }

    public String reason() {
        return reason;
    }
}
