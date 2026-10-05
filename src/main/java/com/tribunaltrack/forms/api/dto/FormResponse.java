package com.tribunaltrack.forms.api.dto;

import com.tribunaltrack.forms.domain.model.FormSubmission;
import java.time.Instant;

public record FormResponse(Long id, Long caseId, String formNumber, String status,
        Long submittedBy, Instant submittedAt, Instant lockedAt, Long insurancePolicyId) {
    public static FormResponse from(FormSubmission submission) {
        return new FormResponse(submission.id(), submission.caseId(),
                submission.formNumber().name(), submission.status().name(),
                submission.submittedBy(), submission.submittedAt(),
                submission.lock().lockedAt(), submission.insurancePolicyId());
    }
}
