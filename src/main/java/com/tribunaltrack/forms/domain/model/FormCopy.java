package com.tribunaltrack.forms.domain.model;

import com.tribunaltrack.forms.domain.vo.CopyRecipientKind;
import com.tribunaltrack.forms.domain.vo.CopyStatus;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.Objects;

/**
 * A statutory form copy addressed to a recipient (Blueprint: recipient routing
 * kept separate from submission). A copy confers only read-only visibility of
 * itself — never form submit/edit rights and never access to another case.
 *
 * <p>Framework-free.
 */
public record FormCopy(
        Long id,
        Long formSubmissionId,
        Long caseId,
        CopyRecipientKind recipientKind,
        Long recipientUserId,
        String recipientLabel,
        CopyStatus status,
        Instant deliveredAt,
        Instant acknowledgedAt,
        String lastError) {

    private static final int LABEL_MAX = 200;
    private static final int ERROR_MAX = 500;

    public FormCopy {
        Objects.requireNonNull(formSubmissionId, "formSubmissionId");
        Objects.requireNonNull(caseId, "caseId");
        Objects.requireNonNull(recipientKind, "recipientKind");
        recipientLabel = requireLabel(recipientLabel);
        Objects.requireNonNull(status, "status");
        if (recipientKind == CopyRecipientKind.INTERNAL_USER && recipientUserId == null) {
            throw new ValidationException("An internal copy must name a recipient user");
        }
        if (recipientKind == CopyRecipientKind.EXTERNAL_PARTY && recipientUserId != null) {
            throw new ValidationException("An external copy must not name a recipient user");
        }
    }

    public static FormCopy internal(Long formSubmissionId, Long caseId, Long recipientUserId, String label) {
        return new FormCopy(null, formSubmissionId, caseId, CopyRecipientKind.INTERNAL_USER,
                recipientUserId, label, CopyStatus.PENDING, null, null, null);
    }

    public static FormCopy external(Long formSubmissionId, Long caseId, String label) {
        return new FormCopy(null, formSubmissionId, caseId, CopyRecipientKind.EXTERNAL_PARTY,
                null, label, CopyStatus.PENDING, null, null, null);
    }

    public static FormCopy rehydrate(Long id, Long formSubmissionId, Long caseId,
            CopyRecipientKind recipientKind, Long recipientUserId, String recipientLabel,
            CopyStatus status, Instant deliveredAt, Instant acknowledgedAt, String lastError) {
        if (id == null) {
            throw new ValidationException("Persisted form copy requires an id");
        }
        return new FormCopy(id, formSubmissionId, caseId, recipientKind, recipientUserId,
                recipientLabel, status, deliveredAt, acknowledgedAt, lastError);
    }

    public FormCopy markDelivered(Instant when) {
        return new FormCopy(id, formSubmissionId, caseId, recipientKind, recipientUserId,
                recipientLabel, CopyStatus.DELIVERED, when, acknowledgedAt, lastError);
    }

    public FormCopy acknowledge(Instant when) {
        return new FormCopy(id, formSubmissionId, caseId, recipientKind, recipientUserId,
                recipientLabel, CopyStatus.ACKNOWLEDGED, deliveredAt == null ? when : deliveredAt,
                when, lastError);
    }

    public FormCopy fail(String error) {
        String trimmed = error == null ? null
                : (error.length() > ERROR_MAX ? error.substring(0, ERROR_MAX) : error);
        return new FormCopy(id, formSubmissionId, caseId, recipientKind, recipientUserId,
                recipientLabel, CopyStatus.FAILED, deliveredAt, acknowledgedAt, trimmed);
    }

    private static String requireLabel(String value) {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Copy recipient label is required");
        }
        String trimmed = value.trim();
        if (trimmed.length() > LABEL_MAX) {
            throw new ValidationException("Copy recipient label must be at most " + LABEL_MAX + " characters");
        }
        return trimmed;
    }
}
