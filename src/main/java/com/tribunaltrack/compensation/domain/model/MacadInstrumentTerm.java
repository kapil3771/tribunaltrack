package com.tribunaltrack.compensation.domain.model;

import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.time.LocalDate;

/**
 * One ordered instalment/term of a MACAD instrument's schedule (Decision C,
 * docs/decisions/MACT_POST_AWARD_LIFECYCLE.md). The date and amount are per-order
 * data: no tenure, interest rate, or statutory default is encoded here.
 */
public record MacadInstrumentTerm(
        Long id,
        Long instrumentId,
        int sequenceNo,
        LocalDate dueDate,
        Money amount,
        String description) {

    private static final int DESCRIPTION_MAX = 255;

    public MacadInstrumentTerm {
        if (sequenceNo < 1) {
            throw new ValidationException("Schedule sequence number must be at least 1");
        }
        if (dueDate == null) {
            throw new ValidationException("Schedule due date is required");
        }
        if (amount == null || amount.isNegative()) {
            throw new ValidationException("Schedule amount must be non-negative");
        }
        if (description != null) {
            String trimmed = description.trim();
            if (trimmed.isEmpty()) {
                description = null;
            } else if (trimmed.length() > DESCRIPTION_MAX) {
                throw new ValidationException(
                        "Schedule description must not exceed " + DESCRIPTION_MAX + " characters");
            } else {
                description = trimmed;
            }
        }
    }
}
