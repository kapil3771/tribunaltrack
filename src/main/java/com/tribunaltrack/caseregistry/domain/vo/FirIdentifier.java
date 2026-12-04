package com.tribunaltrack.caseregistry.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.time.LocalDate;
import java.util.Objects;

/**
 * FIR identity value object (Blueprint §3 {@code FirIdentifier} = FIR no + date +
 * station + section; DD Business Domain 1 "Case / FIR Identification"). Together
 * {@code firNumber} + {@code policeStation} form the case's natural key
 * (Blueprint §4 {@code cases} unique fir_no composite).
 *
 * <p>Framework-free; invariants live here per Blueprint §12. The statutory
 * section (e.g. s.154 CrPC / IPC section charged) is optional on the FAR header.
 */
public final class FirIdentifier {

    private final String firNumber;
    private final LocalDate firDate;
    private final String policeStation;
    private final String section;

    private FirIdentifier(String firNumber, LocalDate firDate, String policeStation, String section) {
        this.firNumber = firNumber;
        this.firDate = firDate;
        this.policeStation = policeStation;
        this.section = section;
    }

    /**
     * Parses and validates FIR identity. {@code firNumber} and {@code policeStation}
     * are mandatory (they form the natural key); {@code firDate} and {@code section}
     * are optional (DD marks them "Not specified"/header-adjacent).
     */
    public static FirIdentifier of(
            String firNumber, LocalDate firDate, String policeStation, String section) {
        String number = requireText(firNumber, "FIR number");
        String station = requireText(policeStation, "Police station");
        String trimmedSection = section == null || section.isBlank() ? null : section.trim();
        return new FirIdentifier(number, firDate, station, trimmedSection);
    }

    private static String requireText(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException(field + " must not be blank");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 100) {
            throw new ValidationException(field + " must not exceed 100 characters");
        }
        return trimmed;
    }

    public String firNumber() {
        return firNumber;
    }

    public LocalDate firDate() {
        return firDate;
    }

    public String policeStation() {
        return policeStation;
    }

    public String section() {
        return section;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof FirIdentifier that
                && firNumber.equals(that.firNumber)
                && policeStation.equals(that.policeStation);
    }

    @Override
    public int hashCode() {
        return Objects.hash(firNumber, policeStation);
    }

    @Override
    public String toString() {
        return firNumber + "@" + policeStation;
    }
}
