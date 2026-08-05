package com.tribunaltrack.identity.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/**
 * Published when a new user is provisioned (Blueprint §9 audit; §2 provisioning).
 */
public final class UserProvisionedEvent extends DomainEvent {

    private final Long userId;
    private final String username;
    private final String roleName;

    public UserProvisionedEvent(Long userId, String username, String roleName) {
        this.userId = userId;
        this.username = username;
        this.roleName = roleName;
    }

    public Long userId() {
        return userId;
    }

    public String username() {
        return username;
    }

    public String roleName() {
        return roleName;
    }
}
