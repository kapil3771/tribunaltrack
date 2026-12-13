package com.tribunaltrack.support;

import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.identity.infra.security.JwtAuthenticationToken;
import java.util.Set;
import org.springframework.security.core.context.SecurityContextHolder;

/** Installs/clears a verified {@link AuthenticatedPrincipal} for unit tests. */
public final class TestPrincipals {

    private TestPrincipals() {
    }

    public static void authenticate(String username, String role, String... permissions) {
        authenticateAs(1L, username, role, permissions);
    }

    /** Installs a principal with an explicit user id (for participant-link tests). */
    public static void authenticateAs(Long userId, String username, String role, String... permissions) {
        AuthenticatedPrincipal principal =
                new AuthenticatedPrincipal(userId, username, role, Set.of(permissions));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(principal));
    }

    public static void clear() {
        SecurityContextHolder.clearContext();
    }
}
