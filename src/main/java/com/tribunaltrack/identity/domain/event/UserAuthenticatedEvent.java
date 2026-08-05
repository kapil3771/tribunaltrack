package com.tribunaltrack.identity.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/**
 * Published when a user successfully authenticates (Blueprint §9 audit captures
 * success and failure). Consumed in-process by Audit/Notification.
 */
public final class UserAuthenticatedEvent extends DomainEvent {

    private final Long userId;
    private final String username;

    public UserAuthenticatedEvent(Long userId, String username) {
        this.userId = userId;
        this.username = username;
    }

    public Long userId() {
        return userId;
    }

    public String username() {
        return username;
    }
}
