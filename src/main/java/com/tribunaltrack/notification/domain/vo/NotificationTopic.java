package com.tribunaltrack.notification.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;

/**
 * A documented STOMP destination (Blueprint §11). Only the three destinations
 * implemented in Sprint 9 can be constructed: {@code /topic/case/{caseId}},
 * {@code /topic/tribunal-updates}, and {@code /topic/awards}.
 *
 * <p>The per-user alert queue {@code /user/{id}/queue/alerts} is deliberately
 * not representable: no authoritative CaseStakeholder → User mapping exists, so
 * recipient rules are not invented.
 */
public record NotificationTopic(String value) {

    private static final String TRIBUNAL_UPDATES = "/topic/tribunal-updates";
    private static final String AWARDS = "/topic/awards";
    private static final String CASE_PREFIX = "/topic/case/";

    public NotificationTopic {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Notification topic is required");
        }
    }

    public static NotificationTopic caseTopic(Long caseId) {
        if (caseId == null) {
            throw new ValidationException("Case id is required for a case notification topic");
        }
        return new NotificationTopic(CASE_PREFIX + caseId);
    }

    public static NotificationTopic tribunalUpdates() {
        return new NotificationTopic(TRIBUNAL_UPDATES);
    }

    public static NotificationTopic awards() {
        return new NotificationTopic(AWARDS);
    }
}
