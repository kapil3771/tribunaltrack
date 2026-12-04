package com.tribunaltrack.forms.domain.event;

import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.event.DomainEvent;

public final class FormSubmittedEvent extends DomainEvent {
    private final Long submissionId;
    private final Long caseId;
    private final FormNumber formNumber;

    public FormSubmittedEvent(Long submissionId, Long caseId, FormNumber formNumber) {
        this.submissionId = submissionId;
        this.caseId = caseId;
        this.formNumber = formNumber;
    }

    public Long submissionId() { return submissionId; }
    public Long caseId() { return caseId; }
    public FormNumber formNumber() { return formNumber; }
}
