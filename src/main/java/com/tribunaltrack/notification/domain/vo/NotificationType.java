package com.tribunaltrack.notification.domain.vo;

/**
 * Notification categories, derived one-to-one from the domain events published
 * by the producer contexts (Blueprint §11). This context introduces no
 * additional event type.
 */
public enum NotificationType {
    FORM_SUBMITTED,
    CASE_STATUS_CHANGED,
    DEADLINE_APPROACHING,
    DEADLINE_BREACHED,
    AWARD_PASSED,
    DOCUMENT_UPLOADED
}
