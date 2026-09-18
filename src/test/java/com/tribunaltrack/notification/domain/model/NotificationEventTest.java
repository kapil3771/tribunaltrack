package com.tribunaltrack.notification.domain.model;

import static org.junit.jupiter.api.Assertions.*;
import com.tribunaltrack.notification.domain.vo.NotificationStatus;
import com.tribunaltrack.notification.domain.vo.NotificationTopic;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationEventTest {

 private static final UUID EVENT_ID = UUID.randomUUID();
 private static final Instant OCCURRED_AT = Instant.parse("2026-08-06T10:00:00Z");

 private NotificationEvent pending() {
  return NotificationEvent.pending(NotificationType.FORM_SUBMITTED, NotificationTopic.caseTopic(1L), 1L, EVENT_ID,
    OCCURRED_AT);
 }

 @Test void pendingStartsWithNoIdAndPendingStatus() {
  NotificationEvent event = pending();
  assertNull(event.id());
  assertEquals(NotificationStatus.PENDING, event.status());
 }

 @Test void lifecycleTransitionsPreserveSourceEventIdentity() {
  NotificationEvent dispatched = pending().withId(11L).markDispatched();
  NotificationEvent failed = pending().withId(11L).markFailed();
  assertEquals(NotificationStatus.DISPATCHED, dispatched.status());
  assertEquals(NotificationStatus.FAILED, failed.status());
  assertEquals(EVENT_ID, dispatched.sourceEventId());
  assertEquals(OCCURRED_AT, failed.occurredAt());
  assertEquals(1L, dispatched.caseId());
 }

 @Test void rejectsMissingRequiredValues() {
  assertThrows(ValidationException.class,
    () -> NotificationEvent.pending(null, NotificationTopic.awards(), 1L, EVENT_ID, OCCURRED_AT));
  assertThrows(ValidationException.class,
    () -> NotificationEvent.pending(NotificationType.AWARD_PASSED, null, 1L, EVENT_ID, OCCURRED_AT));
  assertThrows(ValidationException.class,
    () -> NotificationEvent.pending(NotificationType.AWARD_PASSED, NotificationTopic.awards(), null, EVENT_ID,
      OCCURRED_AT));
  assertThrows(ValidationException.class,
    () -> NotificationEvent.pending(NotificationType.AWARD_PASSED, NotificationTopic.awards(), 1L, null,
      OCCURRED_AT));
  assertThrows(ValidationException.class,
    () -> NotificationEvent.pending(NotificationType.AWARD_PASSED, NotificationTopic.awards(), 1L, EVENT_ID, null));
 }

 @Test void constructsOnlyTheDocumentedTopics() {
  assertEquals("/topic/case/9", NotificationTopic.caseTopic(9L).value());
  assertEquals("/topic/tribunal-updates", NotificationTopic.tribunalUpdates().value());
  assertEquals("/topic/awards", NotificationTopic.awards().value());
  assertThrows(ValidationException.class, () -> NotificationTopic.caseTopic(null));
  assertThrows(ValidationException.class, () -> new NotificationTopic(" "));
 }
}
