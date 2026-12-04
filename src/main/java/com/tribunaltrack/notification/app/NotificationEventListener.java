package com.tribunaltrack.notification.app;

import com.tribunaltrack.compensation.domain.event.AwardPassedEvent;
import com.tribunaltrack.documents.domain.event.DocumentUploadedEvent;
import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import com.tribunaltrack.workflow.domain.event.CaseStatusChangedEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineApproachingEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineBreachedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Consumes the six documented Notification producer events after commit
 * (Blueprint §8, §11) and hands them to {@link NotificationDispatchService}.
 *
 * <p>Notification is consumer-only: producers remain unaware of this context and
 * no producer internals are modified. Cross-context event imports are confined
 * to this app layer, matching the existing WorkflowEventListener precedent.
 * CaseRegisteredEvent is intentionally not consumed because it is absent from
 * the Blueprint §11 producer-event list.
 */
@Component
public class NotificationEventListener {

    private final NotificationDispatchService dispatch;

    public NotificationEventListener(NotificationDispatchService dispatch) {
        this.dispatch = dispatch;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void formSubmitted(FormSubmittedEvent event) {
        dispatch.dispatch(NotificationType.FORM_SUBMITTED, event.caseId(), event.eventId(), event.occurredAt());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void caseStatusChanged(CaseStatusChangedEvent event) {
        dispatch.dispatch(NotificationType.CASE_STATUS_CHANGED, event.caseId(), event.eventId(), event.occurredAt());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void deadlineApproaching(DeadlineApproachingEvent event) {
        dispatch.dispatch(NotificationType.DEADLINE_APPROACHING, event.caseId(), event.eventId(), event.occurredAt());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void deadlineBreached(DeadlineBreachedEvent event) {
        dispatch.dispatch(NotificationType.DEADLINE_BREACHED, event.caseId(), event.eventId(), event.occurredAt());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void awardPassed(AwardPassedEvent event) {
        dispatch.dispatch(NotificationType.AWARD_PASSED, event.caseId(), event.eventId(), event.occurredAt());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void documentUploaded(DocumentUploadedEvent event) {
        dispatch.dispatch(NotificationType.DOCUMENT_UPLOADED, event.caseId(), event.eventId(), event.occurredAt());
    }
}
