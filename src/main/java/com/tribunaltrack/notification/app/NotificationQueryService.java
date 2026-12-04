package com.tribunaltrack.notification.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.repository.CaseParticipantRepository;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.notification.domain.model.NotificationEvent;
import com.tribunaltrack.notification.domain.repository.NotificationEventRepository;
import com.tribunaltrack.notification.domain.vo.NotificationStatus;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.AuthorizationException;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-side queries over the durable notification store (NOTIF-003).
 *
 * <p>Access is case-scoped: a case query and a single-notification read both pass
 * through {@link CaseAccessService#requireCaseRead(Long)}. The per-user feed is
 * derived from the caller's active case participations, filtered through the
 * current case-read policy (there is no manufactured recipient mapping).
 * HTTP JWT verification reloads the account's current status, role and grants.
 */
@Service
public class NotificationQueryService {

    private final NotificationEventRepository notifications;
    private final CaseParticipantRepository participants;
    private final CaseAccessService caseAccess;

    public NotificationQueryService(
            NotificationEventRepository notifications,
            CaseParticipantRepository participants,
            CaseAccessService caseAccess) {
        this.notifications = notifications;
        this.participants = participants;
        this.caseAccess = caseAccess;
    }

    @Transactional(readOnly = true)
    public List<NotificationEvent> listByCase(Long caseId, NotificationStatus status) {
        caseAccess.requireCaseRead(caseId);
        return notifications.findByCaseId(caseId).stream()
                .filter(event -> status == null || event.status() == status)
                .toList();
    }

    @Transactional(readOnly = true)
    public NotificationEvent get(Long notificationId) {
        NotificationEvent event = notifications.findById(notificationId)
                .orElseThrow(() -> ResourceNotFoundException.of("Notification", notificationId));
        caseAccess.requireCaseRead(event.caseId());
        return event;
    }

    @Transactional(readOnly = true)
    public List<NotificationEvent> listForUser(Long userId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof AuthenticatedPrincipal principal)
                || userId == null || !userId.equals(principal.userId())) {
            throw new AuthorizationException("You may only read your own notification feed");
        }
        return participants.activeCaseIds(userId).stream()
                .distinct()
                .filter(caseAccess::canAccessRead)
                .flatMap(caseId -> notifications.findByCaseId(caseId).stream())
                .toList();
    }
}
