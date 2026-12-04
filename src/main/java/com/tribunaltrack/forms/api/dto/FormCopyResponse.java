package com.tribunaltrack.forms.api.dto;

import com.tribunaltrack.forms.app.CopyView;
import com.tribunaltrack.forms.domain.model.FormCopy;
import java.time.Instant;

/** Read model for a statutory form copy. */
public record FormCopyResponse(
        Long id,
        Long formSubmissionId,
        Long caseId,
        String recipientKind,
        Long recipientUserId,
        String recipientLabel,
        String status,
        Instant deliveredAt,
        Instant acknowledgedAt,
        String lastError,
        String formNumber,
        String caseReference,
        Long submittedBy) {

    public static FormCopyResponse from(FormCopy copy) {
        return new FormCopyResponse(copy.id(), copy.formSubmissionId(), copy.caseId(),
                copy.recipientKind().name(), copy.recipientUserId(), copy.recipientLabel(),
                copy.status().name(), copy.deliveredAt(), copy.acknowledgedAt(), copy.lastError(),
                null, null, null);
    }

    public static FormCopyResponse from(CopyView view) {
        FormCopy copy = view.copy();
        return new FormCopyResponse(copy.id(), copy.formSubmissionId(), copy.caseId(),
                copy.recipientKind().name(), copy.recipientUserId(), copy.recipientLabel(),
                copy.status().name(), copy.deliveredAt(), copy.acknowledgedAt(), copy.lastError(),
                view.formNumber(), view.caseReference(), view.submittedBy());
    }
}
