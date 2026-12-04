package com.tribunaltrack.compensation.domain.model;

import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * A protected-fund instrument directed by the Tribunal, with its ordered schedule
 * of instalments/terms (Decision C, docs/decisions/MACT_POST_AWARD_LIFECYCLE.md).
 *
 * <p>Foundation only: this records the instrument and its order-sourced schedule.
 * Actual payments, bank evidence, reconciliation, maturity, premature
 * closure/partial release, and nominee/death handling are separate phases. All
 * amounts, dates, terms and tenure are stored as supplied by the order — none is
 * hard-coded.
 */
public final class MacadInstrument {

    private static final int ORDER_REFERENCE_MAX = 500;
    private static final int INSTRUMENT_MAX = 120;

    private final Long id;
    private final Long caseId;
    private final Long awardId;
    private final String orderReference;
    private final String instrument;
    private final Money principalAmount;
    private final LocalDate openedOn;
    private final String createdBy;
    private final Instant createdAt;
    private final List<MacadInstrumentTerm> terms;

    private MacadInstrument(
            Long id,
            Long caseId,
            Long awardId,
            String orderReference,
            String instrument,
            Money principalAmount,
            LocalDate openedOn,
            String createdBy,
            Instant createdAt,
            List<MacadInstrumentTerm> terms) {
        if (caseId == null || awardId == null) {
            throw new ValidationException("A MACAD instrument must reference a case and an award");
        }
        this.id = id;
        this.caseId = caseId;
        this.awardId = awardId;
        this.orderReference = requireText(orderReference, "Order reference", ORDER_REFERENCE_MAX);
        this.instrument = requireText(instrument, "Instrument", INSTRUMENT_MAX);
        if (principalAmount == null || principalAmount.isNegative()) {
            throw new ValidationException("Instrument principal amount must be non-negative");
        }
        this.principalAmount = principalAmount;
        this.openedOn = openedOn;
        this.createdBy = createdBy;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
        this.terms = requireOrderedTerms(terms);
    }

    /** Creates a new instrument and its schedule from the applicable order. */
    public static MacadInstrument create(
            Long caseId,
            Long awardId,
            String orderReference,
            String instrument,
            Money principalAmount,
            LocalDate openedOn,
            List<MacadInstrumentTerm> terms) {
        return new MacadInstrument(
                null, caseId, awardId, orderReference, instrument, principalAmount, openedOn,
                null, null, terms);
    }

    /** Reconstitutes a persisted instrument without re-deriving its schedule. */
    public static MacadInstrument rehydrate(
            Long id,
            Long caseId,
            Long awardId,
            String orderReference,
            String instrument,
            Money principalAmount,
            LocalDate openedOn,
            String createdBy,
            Instant createdAt,
            List<MacadInstrumentTerm> terms) {
        return new MacadInstrument(
                id, caseId, awardId, orderReference, instrument, principalAmount, openedOn,
                createdBy, createdAt, terms);
    }

    private static List<MacadInstrumentTerm> requireOrderedTerms(List<MacadInstrumentTerm> terms) {
        if (terms == null || terms.isEmpty()) {
            throw new ValidationException("A MACAD instrument requires at least one scheduled term");
        }
        int previous = 0;
        for (MacadInstrumentTerm term : terms) {
            Objects.requireNonNull(term, "term");
            if (term.sequenceNo() <= previous) {
                throw new ValidationException(
                        "Schedule terms must be ordered by strictly increasing sequence number");
            }
            previous = term.sequenceNo();
        }
        return List.copyOf(terms);
    }

    private static String requireText(String value, String label, int max) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + " is required");
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new ValidationException(label + " must not exceed " + max + " characters");
        }
        return trimmed;
    }

    public Long id() {
        return id;
    }

    public Long caseId() {
        return caseId;
    }

    public Long awardId() {
        return awardId;
    }

    public String orderReference() {
        return orderReference;
    }

    public String instrument() {
        return instrument;
    }

    public Money principalAmount() {
        return principalAmount;
    }

    public LocalDate openedOn() {
        return openedOn;
    }

    public String createdBy() {
        return createdBy;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public List<MacadInstrumentTerm> terms() {
        return terms;
    }
}
