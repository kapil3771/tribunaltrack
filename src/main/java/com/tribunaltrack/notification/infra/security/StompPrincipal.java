package com.tribunaltrack.notification.infra.security;

import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import java.security.Principal;

/**
 * STOMP session principal bound at CONNECT. It carries the verified
 * {@link AuthenticatedPrincipal} as the session identity. Authorization uses the
 * reverified session token, never this CONNECT-time snapshot of role/grants.
 */
public record StompPrincipal(AuthenticatedPrincipal principal) implements Principal {

    @Override
    public String getName() {
        return principal.username();
    }
}
