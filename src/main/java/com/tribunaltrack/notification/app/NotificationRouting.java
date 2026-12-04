package com.tribunaltrack.notification.app;

import com.tribunaltrack.notification.domain.vo.NotificationTopic;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import org.springframework.stereotype.Service;

/**
 * Maps each consumed producer event to its documented STOMP destination
 * (Blueprint §11). The Blueprint names the topics and the producers but does not
 * tabulate the pairing, so the mapping follows the topic semantics:
 * case-scoped events reach {@code /topic/case/{caseId}}, deadline events reach
 * {@code /topic/tribunal-updates}, and award events reach {@code /topic/awards}.
 * No other destination is produced.
 */
@Service
public class NotificationRouting {

    public NotificationTopic route(NotificationType type, Long caseId) {
        return switch (type) {
            case FORM_SUBMITTED, CASE_STATUS_CHANGED, DOCUMENT_UPLOADED -> NotificationTopic.caseTopic(caseId);
            case DEADLINE_APPROACHING, DEADLINE_BREACHED -> NotificationTopic.tribunalUpdates();
            case AWARD_PASSED -> NotificationTopic.awards();
        };
    }
}
