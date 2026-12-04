package com.tribunaltrack.compensation.app;

import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.shared.exception.AuthorizationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Rechecks the live account at financial transitions, including direct service calls. */
@Component
public class CompensationAuthorization {
    private final UserRepository users;
    public CompensationAuthorization(UserRepository users) { this.users = users; }

    public AuthenticatedPrincipal require(String permission) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof AuthenticatedPrincipal principal))
            throw new AuthorizationException("An active account is required");
        var user = users.findById(principal.userId()).filter(u -> u.canAuthenticateAt(java.time.Instant.now())
                && u.username().value().equals(principal.username())
                && u.role().name().value().equals(principal.roleName()))
                .orElseThrow(() -> new AuthorizationException("Account status or role has changed; sign in again"));
        if (!user.effectivePermissions().contains(PermissionCode.of(permission)))
            throw new AuthorizationException(permission + " permission is required");
        return principal;
    }

    public AuthenticatedPrincipal requireTribunal(String permission) {
        var principal = require(permission);
        if (!"TRIBUNAL_CLERK".equals(principal.roleName()))
            throw new AuthorizationException("Only the Tribunal Clerk may review or finalize an award");
        return principal;
    }
}
