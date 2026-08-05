package com.tribunaltrack.caseregistry.domain.model;

import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.shared.exception.ValidationException;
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

    private Case(
            Long id,
            FirIdentifier fir,
            LocalDate accidentDate,
            LocalTime accidentTime,
            String accidentPlace,
            NatureOfAccident natureOfAccident,
            CaseStatus status) {
        this.fir = Objects.requireNonNull(fir, "fir");
        this.status = Objects.requireNonNull(status, "status");
        this.id = id;
        this.accidentDate = accidentDate;
        this.accidentTime = accidentTime;
        this.accidentPlace = accidentPlace(accidentPlace);
        this.natureOfAccident = natureOfAccident;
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
                CaseStatus.REGISTERED);
    }

    /** Reconstitutes a persisted case. */
    public static Case rehydrate(
            Long id,
            FirIdentifier fir,
            LocalDate accidentDate,
            LocalTime accidentTime,
            String accidentPlace,
            NatureOfAccident natureOfAccident,
            CaseStatus status) {
        if (id == null) {
            throw new ValidationException("Persisted case requires an id");
        }
        return new Case(id, fir, accidentDate, accidentTime, accidentPlace, natureOfAccident, status);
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
