package com.tribunaltrack.notification.infra.scheduling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.tribunaltrack.notification.app.NotificationDeliveryProperties;
import com.tribunaltrack.notification.app.NotificationDispatchService;
import com.tribunaltrack.notification.app.NotificationRetryPolicy;
import com.tribunaltrack.notification.app.NotificationRouting;
import com.tribunaltrack.notification.app.port.EventPublisher;
import com.tribunaltrack.notification.domain.model.NotificationEvent;
import com.tribunaltrack.notification.domain.vo.NotificationStatus;
import com.tribunaltrack.notification.domain.vo.NotificationTopic;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import com.tribunaltrack.notification.infra.persistence.InMemoryNotificationEventStore;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NotificationRelayWorkerTest {

    private InMemoryNotificationEventStore store;
    private EventPublisher publisher;
    private NotificationDispatchService dispatch;
    private NotificationDeliveryProperties properties;

    @BeforeEach
    void setUp() {
        properties = new NotificationDeliveryProperties(
                true, 2, Duration.ofSeconds(1), 2.0, Duration.ofSeconds(10), 50);
        store = new InMemoryNotificationEventStore();
        publisher = mock(EventPublisher.class);
        dispatch = new NotificationDispatchService(store, new NotificationRouting(), publisher,
                new NotificationRetryPolicy(properties));
    }

    private NotificationEvent seededDueRetry(long caseId) {
        NotificationEvent pending = store.save(NotificationEvent.pending(
                NotificationType.FORM_SUBMITTED, NotificationTopic.caseTopic(caseId), caseId,
                UUID.randomUUID(), Instant.now().minusSeconds(120)));
        return store.save(pending.scheduledRetry("broker unavailable", Instant.now().minusSeconds(1)));
    }

    @Test
    void retriesDueRowAndDispatches() {
        NotificationEvent due = seededDueRetry(7L);
        new NotificationRelayWorker(store, dispatch, properties).relayDueNotifications();
        assertEquals(NotificationStatus.DISPATCHED, store.findById(due.id()).orElseThrow().status());
    }

    @Test
    void exhaustedBudgetMovesRowToDeadLetter() {
        NotificationEvent due = seededDueRetry(8L); // attempts = 1, max = 2
        doThrow(new IllegalStateException("still down")).when(publisher).publish(any());
        new NotificationRelayWorker(store, dispatch, properties).relayDueNotifications();
        NotificationEvent after = store.findById(due.id()).orElseThrow();
        assertEquals(NotificationStatus.DEAD_LETTER, after.status());
        assertEquals(2, after.attempts());
    }

    @Test
    void skipsRowsThatAreNotYetDue() {
        NotificationEvent pending = store.save(NotificationEvent.pending(
                NotificationType.AWARD_PASSED, NotificationTopic.awards(), 9L, UUID.randomUUID(), Instant.now()));
        store.save(pending.scheduledRetry("boom", Instant.now().plusSeconds(600)));
        new NotificationRelayWorker(store, dispatch, properties).relayDueNotifications();
        verify(publisher, never()).publish(any());
    }

    @Test
    void dispatchedRowsAreNotRedelivered() {
        NotificationEvent pending = store.save(NotificationEvent.pending(
                NotificationType.AWARD_PASSED, NotificationTopic.awards(), 10L, UUID.randomUUID(), Instant.now()));
        NotificationEvent dispatched = store.save(pending.markDispatched());
        new NotificationRelayWorker(store, dispatch, properties).relayDueNotifications();
        verify(publisher, never()).publish(any());
        assertEquals(NotificationStatus.DISPATCHED, store.findById(dispatched.id()).orElseThrow().status());
    }
}
