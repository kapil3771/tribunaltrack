package com.tribunaltrack.notification.infra.security;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.identity.infra.security.JwtAuthenticationToken;
import com.tribunaltrack.shared.exception.AuthenticationException;
import com.tribunaltrack.shared.exception.AuthorizationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Subscription and delivery authorization for the notification STOMP broker.
 * CONNECT only proves <em>who</em> the session is; this class decides which
 * destinations that identity may subscribe to, reusing the existing REST policy
 * rather than a parallel rule:
 *
 * <ul>
 *   <li>{@code /topic/case/{caseId}} — the case-read policy
 *       ({@link CaseAccessService#requireCaseRead(Long)}: creator, oversight, or
 *       an active role-matching participant).</li>
 *   <li>{@code /topic/awards} and {@code /topic/tribunal-updates} — the existing
 *       tribunal oversight roles only ({@link CaseAccessService#OVERSIGHT_ROLES}).</li>
 *   <li>any other destination (malformed, unknown, unrecognized) — denied.</li>
 * </ul>
 *
 * <p>The STOMP inbound channel runs outside the servlet security context, so the
 * verified principal is installed into a {@code SecurityContextHolder} for the
 * duration of the {@link CaseAccessService} call and restored afterwards.
 */
@Component
public class NotificationSubscriptionAuthorizer {

    public static final String CASE_TOPIC_PREFIX = "/topic/case/";
    public static final String AWARDS_TOPIC = "/topic/awards";
    public static final String TRIBUNAL_UPDATES_TOPIC = "/topic/tribunal-updates";

    private final CaseAccessService caseAccess;

    public NotificationSubscriptionAuthorizer(CaseAccessService caseAccess) {
        this.caseAccess = caseAccess;
    }

    /** Authorizes a subscription, throwing for a missing identity or denied destination. */
    public void authorize(AuthenticatedPrincipal principal, String destination) {
        if (principal == null) {
            throw new AuthenticationException("Authentication is required to subscribe");
        }
        if (principal.permissions() == null || !principal.permissions().contains("NOTIFICATION_READ")) {
            throw new AuthorizationException("Notification read permission is required");
        }
        if (!StringUtils.hasText(destination)) {
            throw new AuthorizationException("A subscription destination is required");
        }
        if (destination.startsWith(CASE_TOPIC_PREFIX)) {
            requireCaseRead(principal, parseCaseId(destination));
            return;
        }
        if (AWARDS_TOPIC.equals(destination) || TRIBUNAL_UPDATES_TOPIC.equals(destination)) {
            if (principal.roleName() == null
                    || !CaseAccessService.OVERSIGHT_ROLES.contains(principal.roleName())) {
                throw new AuthorizationException(
                        "Role is not authorized to subscribe to " + destination);
            }
            return;
        }
        throw new AuthorizationException("Subscription to " + destination + " is not permitted");
    }

    private Long parseCaseId(String destination) {
        String raw = destination.substring(CASE_TOPIC_PREFIX.length());
        try {
            long caseId = Long.parseLong(raw);
            if (caseId <= 0) {
                throw new NumberFormatException();
            }
            return caseId;
        } catch (NumberFormatException exception) {
            throw new AuthorizationException("Malformed case subscription destination: " + destination);
        }
    }

    private void requireCaseRead(AuthenticatedPrincipal principal, Long caseId) {
        SecurityContext previous = SecurityContextHolder.getContext();
        SecurityContext current = SecurityContextHolder.createEmptyContext();
        current.setAuthentication(new JwtAuthenticationToken(principal));
        try {
            SecurityContextHolder.setContext(current);
            caseAccess.requireCaseRead(caseId);
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }
}
