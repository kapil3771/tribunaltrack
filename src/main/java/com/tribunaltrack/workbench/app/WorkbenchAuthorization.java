package com.tribunaltrack.workbench.app;

import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.shared.exception.AuthorizationException;
import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Live read authorization for composed projections, including direct service calls. */
@Component
public class WorkbenchAuthorization {
    public record Access(AuthenticatedPrincipal principal, Set<String> permissions) {
        public boolean has(String permission) { return permissions.contains(permission); }
        public boolean hasAll(String... required) {
            return java.util.Arrays.stream(required).allMatch(this::has);
        }
        public void require(String permission) {
            if (!has(permission)) throw new AuthorizationException(permission + " permission is required");
        }
    }

    private final UserRepository users;
    public WorkbenchAuthorization(UserRepository users) { this.users = users; }

    public Access current() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof AuthenticatedPrincipal principal)
                || principal.userId() == null)
            throw new AuthorizationException("An active account is required");
        var user = users.findById(principal.userId())
                .filter(u -> u.canAuthenticateAt(Instant.now())
                        && u.username().value().equals(principal.username())
                        && u.role().name().value().equals(principal.roleName()))
                .orElseThrow(() -> new AuthorizationException("Account status or role has changed; sign in again"));
        return new Access(principal, user.effectivePermissions().stream()
                .map(p -> p.value()).collect(Collectors.toUnmodifiableSet()));
    }
}
