package com.tribunaltrack.forms.app;

import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Creates statutory copy records as part of the same transaction that persists a
 * successful form submission. If copy creation fails, the submission rolls back
 * with it, so the two never diverge.
 */
@Component
public class FormCopyRoutingListener {

    private final FormCopyService copies;

    public FormCopyRoutingListener(FormCopyService copies) {
        this.copies = copies;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void formSubmitted(FormSubmittedEvent event) {
        copies.routeForSubmission(event.submissionId());
    }
}
