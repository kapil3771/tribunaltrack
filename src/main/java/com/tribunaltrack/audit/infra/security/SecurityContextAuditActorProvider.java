package com.tribunaltrack.audit.infra.security;

import com.tribunaltrack.audit.app.port.AuditActorProvider;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Resolves the acting user from the existing stateless JWT security context
 * (Blueprint §9). Uses only Identity's public {@link AuthenticatedPrincipal}
 * port; Identity internals are untouched. Returns {@code null} when the request
 * is anonymous, which is why {@code audit_logs.user_id} is nullable.
 */
@Component
public class SecurityContextAuditActorProvider implements AuditActorProvider {

    @Override
    public Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedPrincipal principal) {
            return principal.userId();
        }
        return null;
    }
}
