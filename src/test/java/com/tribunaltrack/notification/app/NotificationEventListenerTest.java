package com.tribunaltrack.notification.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.compensation.domain.event.AwardPassedEvent;
import com.tribunaltrack.compensation.domain.vo.AwardBasis;
import com.tribunaltrack.documents.domain.event.DocumentUploadedEvent;
import com.tribunaltrack.documents.domain.vo.DocumentCategory;
import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import com.tribunaltrack.shared.vo.Money;
import com.tribunaltrack.workflow.domain.event.CaseStatusChangedEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineApproachingEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineBreachedEvent;
import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class NotificationEventListenerTest {

 private final NotificationDispatchService dispatch = mock(NotificationDispatchService.class);
 private final NotificationEventListener listener = new NotificationEventListener(dispatch);

 @Test void consumesFormSubmitted() {
  FormSubmittedEvent event = new FormSubmittedEvent(1L, 20L, FormNumber.I);
  listener.formSubmitted(event);
  verify(dispatch).dispatch(NotificationType.FORM_SUBMITTED, 20L, event.eventId(), event.occurredAt());
 }

 @Test void consumesCaseStatusChanged() {
  CaseStatusChangedEvent event = new CaseStatusChangedEvent(21L, CaseStatus.REGISTERED, CaseStatus.FAR_FILED);
  listener.caseStatusChanged(event);
  verify(dispatch).dispatch(NotificationType.CASE_STATUS_CHANGED, 21L, event.eventId(), event.occurredAt());
 }

 @Test void consumesDeadlineApproaching() {
  DeadlineApproachingEvent event = new DeadlineApproachingEvent(22L, MilestoneType.IAR, LocalDate.now().plusDays(3));
  listener.deadlineApproaching(event);
  verify(dispatch).dispatch(NotificationType.DEADLINE_APPROACHING, 22L, event.eventId(), event.occurredAt());
 }

 @Test void consumesDeadlineBreached() {
  DeadlineBreachedEvent event = new DeadlineBreachedEvent(23L, MilestoneType.DAR, LocalDate.now().minusDays(1));
  listener.deadlineBreached(event);
  verify(dispatch).dispatch(NotificationType.DEADLINE_BREACHED, 23L, event.eventId(), event.occurredAt());
 }

 @Test void consumesAwardPassed() {
  AwardPassedEvent event = new AwardPassedEvent(5L, 24L, AwardBasis.CONSENT, Money.inr(1000));
  listener.awardPassed(event);
  verify(dispatch).dispatch(NotificationType.AWARD_PASSED, 24L, event.eventId(), event.occurredAt());
 }

 @Test void consumesDocumentUploaded() {
  DocumentUploadedEvent event = new DocumentUploadedEvent(6L, 25L, DocumentCategory.FIR_COPY, 1);
  listener.documentUploaded(event);
  verify(dispatch).dispatch(NotificationType.DOCUMENT_UPLOADED, 25L, event.eventId(), event.occurredAt());
 }

 @Test void consumesExactlyTheSixDocumentedProducerEvents() {
  long consumers = java.util.Arrays.stream(NotificationEventListener.class.getDeclaredMethods())
    .filter(m -> m.isAnnotationPresent(org.springframework.transaction.event.TransactionalEventListener.class))
    .count();
  assertEquals(6, consumers);
 }
}
