package com.tribunaltrack.notification.app;

import static org.junit.jupiter.api.Assertions.*;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class NotificationRoutingTest {

 private final NotificationRouting routing = new NotificationRouting();

 @Test void caseScopedEventsRouteToTheCaseTopic() {
  assertEquals("/topic/case/42", routing.route(NotificationType.FORM_SUBMITTED, 42L).value());
  assertEquals("/topic/case/42", routing.route(NotificationType.CASE_STATUS_CHANGED, 42L).value());
  assertEquals("/topic/case/42", routing.route(NotificationType.DOCUMENT_UPLOADED, 42L).value());
 }

 @Test void deadlineEventsRouteToTribunalUpdates() {
  assertEquals("/topic/tribunal-updates", routing.route(NotificationType.DEADLINE_APPROACHING, 42L).value());
  assertEquals("/topic/tribunal-updates", routing.route(NotificationType.DEADLINE_BREACHED, 42L).value());
 }

 @Test void awardEventsRouteToAwards() {
  assertEquals("/topic/awards", routing.route(NotificationType.AWARD_PASSED, 42L).value());
 }

 @Test void caseTopicRequiresACaseId() {
  assertThrows(ValidationException.class, () -> routing.route(NotificationType.FORM_SUBMITTED, null));
 }
}
