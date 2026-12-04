package com.tribunaltrack.caseregistry.domain.model;

import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.ClosureBasis;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

/**
 * Case aggregate root (Blueprint §2 Case Registry owns {@code Case} (root); §3
 * "Case + accident core + stakeholder references + status"; §4 {@code cases}
 * table). Carries the FIR identity ({@link FirIdentifier}) and the accident core
 * anchor particulars (DD Business Domains 1 &amp; 2) plus the registration
 * {@link CaseStatus}.
 *
 * <p>The stakeholder graph (persons/roles), vehicles and insurance policies are
 * large, independently-managed collections referenced by {@code caseId} through
 * their own repositories and services ({@code StakeholderService},
 * {@code VehicleService}, {@code InsuranceService}) rather than held in-memory on
 * the root — consistent with the Blueprint's per-concern service split (§6).
 * Framework-free.
 */
public final class Case {

    private final Long id;
    private FirIdentifier fir;
    private LocalDate accidentDate;
    private LocalTime accidentTime;
    private String accidentPlace;
    private NatureOfAccident natureOfAccident;
    private CaseStatus status;
    private final String createdBy;
    private ClosureBasis closureBasis;
    private String closureEvidenceReference;
    private String closureReason;
    private Instant closedAt;
    private CaseStatus statusBeforeClosure;
    private Instant revivedAt;
    private String revivalOrderReference;

    private Case(
            Long id,
            FirIdentifier fir,
            LocalDate accidentDate,
            LocalTime accidentTime,
            String accidentPlace,
            NatureOfAccident natureOfAccident,
            CaseStatus status,
            String createdBy,
            ClosureBasis closureBasis,
            String closureEvidenceReference,
            String closureReason,
            Instant closedAt,
            CaseStatus statusBeforeClosure,
            Instant revivedAt,
            String revivalOrderReference) {
        this.fir = Objects.requireNonNull(fir, "fir");
        this.status = Objects.requireNonNull(status, "status");
        this.id = id;
        this.accidentDate = accidentDate;
        this.accidentTime = accidentTime;
        this.accidentPlace = accidentPlace(accidentPlace);
        this.natureOfAccident = natureOfAccident;
        this.createdBy = createdBy;
        this.closureBasis = closureBasis;
        this.closureEvidenceReference = closureEvidenceReference;
        this.closureReason = closureReason;
        this.closedAt = closedAt;
        this.statusBeforeClosure = statusBeforeClosure;
        this.revivedAt = revivedAt;
        this.revivalOrderReference = revivalOrderReference;
    }

    /**
     * Registers a new case. The accident date is the statutory anchor for
     * downstream deadline generation (DD item 1 note; LEGAL_PROCESS §4.1), so it is
     * mandatory and may not be in the future.
     */
    public static Case register(
            FirIdentifier fir,
            LocalDate accidentDate,
            LocalTime accidentTime,
            String accidentPlace,
            NatureOfAccident natureOfAccident) {
        if (accidentDate == null) {
            throw new ValidationException("Accident date is required to register a case");
        }
        return new Case(
                null, fir, accidentDate, accidentTime, accidentPlace, natureOfAccident,
                CaseStatus.REGISTERED, null, null, null, null, null, null, null, null);
    }

    /** Reconstitutes a persisted case without ownership metadata. */
    public static Case rehydrate(
            Long id,
            FirIdentifier fir,
            LocalDate accidentDate,
            LocalTime accidentTime,
            String accidentPlace,
            NatureOfAccident natureOfAccident,
            CaseStatus status) {
        return rehydrate(
                id, fir, accidentDate, accidentTime, accidentPlace, natureOfAccident, status, null);
    }

    /**
     * Reconstitutes a persisted case. {@code createdBy} is the registering
     * principal's username (the case's ownership signal, populated from the audit
     * column); it is null for pre-existing/system rows.
     */
    public static Case rehydrate(
            Long id,
            FirIdentifier fir,
            LocalDate accidentDate,
            LocalTime accidentTime,
            String accidentPlace,
            NatureOfAccident natureOfAccident,
            CaseStatus status,
            String createdBy) {
        if (id == null) {
            throw new ValidationException("Persisted case requires an id");
        }
        return new Case(
                id, fir, accidentDate, accidentTime, accidentPlace, natureOfAccident, status,
                createdBy, null, null, null, null, null, null, null);
    }

    /**
     * Reconstitutes a persisted case including its closure/revival record. The
     * pre-closure status is retained so a closed matter can be revived to the
     * exact state it left, without inventing a state or skipping workflow gates.
     */
    public static Case rehydrate(
            Long id,
            FirIdentifier fir,
            LocalDate accidentDate,
            LocalTime accidentTime,
            String accidentPlace,
            NatureOfAccident natureOfAccident,
            CaseStatus status,
            String createdBy,
            ClosureBasis closureBasis,
            String closureEvidenceReference,
            String closureReason,
            Instant closedAt,
            CaseStatus statusBeforeClosure,
            Instant revivedAt,
            String revivalOrderReference) {
        if (id == null) {
            throw new ValidationException("Persisted case requires an id");
        }
        return new Case(
                id, fir, accidentDate, accidentTime, accidentPlace, natureOfAccident, status,
                createdBy, closureBasis, closureEvidenceReference, closureReason, closedAt,
                statusBeforeClosure, revivedAt, revivalOrderReference);
    }

    /** Amends the accident core particulars (FIR identity is immutable once set). */
    public void amendAccidentParticulars(
            LocalDate accidentDate,
            LocalTime accidentTime,
            String accidentPlace,
            NatureOfAccident natureOfAccident) {
        if (accidentDate == null) {
            throw new ValidationException("Accident date is required");
        }
        this.accidentDate = accidentDate;
        this.accidentTime = accidentTime;
        this.accidentPlace = accidentPlace(accidentPlace);
        this.natureOfAccident = natureOfAccident;
    }

    /** Corrects the statutory section carried on the FIR identity. */
    public void amendFirSection(String section) {
        this.fir = FirIdentifier.of(
                fir.firNumber(), fir.firDate(), fir.policeStation(), section);
    }

    /** Advances the registration status (e.g. DRAFT → REGISTERED). */
    public void changeStatus(CaseStatus status) {
        this.status = Objects.requireNonNull(status, "status");
    }

    /**
     * Closes the matter for a recorded basis and evidence/order reference
     * (Decision D). The pre-closure status is captured so the closure can be
     * reversed by {@link #revive(String, Instant)}. Requires an evidence/order
     * reference; the closure basis determines the valid source state, which is
     * enforced by the workflow service.
     */
    public void close(ClosureBasis basis, String evidenceReference, String reason, Instant at) {
        if (status == CaseStatus.CLOSED) {
            throw new ValidationException("Case is already closed");
        }
        if (basis == null) {
            throw new ValidationException("A closure basis is required");
        }
        this.closureBasis = basis;
        this.closureEvidenceReference =
                requireText(evidenceReference, "Closure evidence/order reference", 500);
        this.closureReason = reason == null || reason.isBlank()
                ? null
                : requireText(reason, "Closure reason", 1000);
        this.closedAt = at == null ? Instant.now() : at;
        this.statusBeforeClosure = this.status;
        this.status = CaseStatus.CLOSED;
    }

    /**
     * Revives a closed matter with an order reference (Decision D). Restores the
     * exact pre-closure status; it does not invent a state or bypass workflow
     * gates. Only a closed case can be revived.
     */
    public void revive(String orderReference, Instant at) {
        if (status != CaseStatus.CLOSED) {
            throw new ValidationException("Only a closed case can be revived");
        }
        if (statusBeforeClosure == null) {
            throw new ValidationException(
                    "The case's pre-closure status is not recorded; revival target is unknown");
        }
        this.revivalOrderReference = requireText(orderReference, "Revival order reference", 500);
        this.revivedAt = at == null ? Instant.now() : at;
        this.status = statusBeforeClosure;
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

    private static String accidentPlace(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 255) {
            throw new ValidationException("Accident place must not exceed 255 characters");
        }
        return trimmed;
    }

    public Long id() {
        return id;
    }

    public FirIdentifier fir() {
        return fir;
    }

    public LocalDate accidentDate() {
        return accidentDate;
    }

    public LocalTime accidentTime() {
        return accidentTime;
    }

    public String accidentPlace() {
        return accidentPlace;
    }

    public NatureOfAccident natureOfAccident() {
        return natureOfAccident;
    }

    public CaseStatus status() {
        return status;
    }

    /** Username of the principal that registered this case; null if unknown/system. */
    public String createdBy() {
        return createdBy;
    }

    public ClosureBasis closureBasis() {
        return closureBasis;
    }

    public String closureEvidenceReference() {
        return closureEvidenceReference;
    }

    public String closureReason() {
        return closureReason;
    }

    public Instant closedAt() {
        return closedAt;
    }

    public CaseStatus statusBeforeClosure() {
        return statusBeforeClosure;
    }

    public Instant revivedAt() {
        return revivedAt;
    }

    public String revivalOrderReference() {
        return revivalOrderReference;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Case that && id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id == null ? System.identityHashCode(this) : id.hashCode();
    }

    @Override
    public String toString() {
        return "Case[" + (id == null ? "new" : id) + ", fir=" + fir + "]";
    }
}
