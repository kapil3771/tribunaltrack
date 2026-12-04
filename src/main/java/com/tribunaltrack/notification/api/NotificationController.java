package com.tribunaltrack.notification.api;

import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.notification.api.dto.NotificationResponse;
import com.tribunaltrack.notification.app.NotificationQueryService;
import com.tribunaltrack.notification.domain.vo.NotificationStatus;
import com.tribunaltrack.shared.exception.AuthorizationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Durable notification query endpoints (NOTIF-003). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Notifications", description = "Query durable notification/outbox records")
public class NotificationController {

    private final NotificationQueryService notifications;

    public NotificationController(NotificationQueryService notifications) {
        this.notifications = notifications;
    }

    @GetMapping("/cases/{caseId}/notifications")
    @PreAuthorize("hasAuthority('NOTIFICATION_READ')")
    @Operation(summary = "List notifications for a case, optionally filtered by status")
    public List<NotificationResponse> listByCase(
            @PathVariable Long caseId, @RequestParam(required = false) NotificationStatus status) {
        return notifications.listByCase(caseId, status).stream().map(NotificationResponse::from).toList();
    }

    @GetMapping("/notifications/me")
    @PreAuthorize("hasAuthority('NOTIFICATION_READ')")
    @Operation(summary = "List notifications across the caller's active case participations")
    public List<NotificationResponse> myNotifications(
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        if (principal == null || principal.userId() == null) {
            throw new AuthorizationException("Authentication is required");
        }
        return notifications.listForUser(principal.userId()).stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @GetMapping("/notifications/{notificationId}")
    @PreAuthorize("hasAuthority('NOTIFICATION_READ')")
    @Operation(summary = "Get a durable notification")
    public NotificationResponse get(@PathVariable Long notificationId) {
        return NotificationResponse.from(notifications.get(notificationId));
    }
}
