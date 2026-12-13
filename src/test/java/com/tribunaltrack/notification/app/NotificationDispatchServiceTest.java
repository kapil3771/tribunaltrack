package com.tribunaltrack.notification.app;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import com.tribunaltrack.notification.app.port.EventPublisher;
import com.tribunaltrack.notification.domain.model.NotificationEvent;
import com.tribunaltrack.notification.domain.vo.NotificationStatus;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import com.tribunaltrack.notification.infra.persistence.InMemoryNotificationEventStore;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class NotificationDispatchServiceTest {

 private InMemoryNotificationEventStore store;
 private EventPublisher publisher;
 private NotificationDispatchService service;

 @BeforeEach void setUp() {
  store = new InMemoryNotificationEventStore();
  publisher = mock(EventPublisher.class);
  service = new NotificationDispatchService(store, new NotificationRouting(), publisher,
    new NotificationRetryPolicy(new NotificationDeliveryProperties(
        true, 3, Duration.ofSeconds(30), 2.0, Duration.ofMinutes(30), 100)));
 }

 @Test void dispatchRecordsAndPublishesOnTheRoutedTopic() {
  UUID eventId = UUID.randomUUID();
  Instant occurredAt = Instant.parse("2026-08-06T00:00:00Z");
  NotificationEvent result = service.dispatch(NotificationType.FORM_SUBMITTED, 7L, eventId, occurredAt);
  assertNotNull(result.id());
  assertEquals(NotificationStatus.DISPATCHED, result.status());
  assertEquals("/topic/case/7", result.topic().value());
  ArgumentCaptor<NotificationEvent> sent = ArgumentCaptor.forClass(NotificationEvent.class);
  verify(publisher).publish(sent.capture());
  assertEquals(NotificationType.FORM_SUBMITTED, sent.getValue().type());
  assertEquals(7L, sent.getValue().caseId());
  assertEquals(eventId, sent.getValue().sourceEventId());
  assertEquals(occurredAt, sent.getValue().occurredAt());
  assertEquals(NotificationStatus.DISPATCHED, store.findById(result.id()).orElseThrow().status());
 }

 @Test void publisherFailureMarksFailedWithoutThrowing() {
  doThrow(new IllegalStateException("broker unavailable")).when(publisher).publish(any());
  NotificationEvent result = service.dispatch(NotificationType.AWARD_PASSED, 3L, UUID.randomUUID(), Instant.now());
  assertEquals(NotificationStatus.FAILED, result.status());
  assertEquals(NotificationStatus.FAILED, store.findById(result.id()).orElseThrow().status());
 }

 @Test void publisherFailureDoesNotCorruptLaterDispatches() {
  doThrow(new IllegalStateException("broker unavailable")).when(publisher).publish(any());
  service.dispatch(NotificationType.AWARD_PASSED, 3L, UUID.randomUUID(), Instant.now());
  reset(publisher);
  NotificationEvent recovered = service.dispatch(NotificationType.DEADLINE_BREACHED, 9L, UUID.randomUUID(),
    Instant.now());
  assertEquals(NotificationStatus.DISPATCHED, recovered.status());
  assertEquals("/topic/tribunal-updates", recovered.topic().value());
  verify(publisher).publish(any(NotificationEvent.class));
 }
}
