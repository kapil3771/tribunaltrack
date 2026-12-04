package com.tribunaltrack.compensation.domain.model;

import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.time.Instant;
import java.time.LocalDate;

/** A recorded final settlement of a matured MACAD instrument (MACAD-003). */
public record MacadSettlement(
        Long id,
        Long instrumentId,
        Long caseId,
        Long awardId,
        LocalDate settledOn,
        Money totalScheduled,
        Money totalPaid,
        String note,
        Long recordedBy,
        Instant createdAt) {

    public MacadSettlement {
        if (instrumentId == null || caseId == null || awardId == null) {
            throw new ValidationException("A settlement must reference an instrument, case and award");
        }
        if (settledOn == null) {
            throw new ValidationException("A settlement date is required");
        }
        if (totalScheduled == null || totalPaid == null) {
            throw new ValidationException("Settlement totals are required");
        }
        if (note != null && note.length() > 1000) {
            throw new ValidationException("Settlement note must not exceed 1000 characters");
        }
    }

    public static MacadSettlement record(
            Long instrumentId, Long caseId, Long awardId, LocalDate settledOn, Money totalScheduled,
            Money totalPaid, String note, Long actor) {
        String trimmed = note == null || note.isBlank() ? null : note.trim();
        return new MacadSettlement(null, instrumentId, caseId, awardId, settledOn, totalScheduled,
                totalPaid, trimmed, actor, Instant.now());
    }
}
