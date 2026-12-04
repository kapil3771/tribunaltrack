package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.cases.dto.CreateCaseRequest;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Raw "New Case" dialog values, validated client-side against the frozen create-case
 * contract before submission. Required by the backend: FIR number and police station (both
 * non-blank and at most 100 characters, matching {@code FirIdentifier}) and the accident
 * date. FIR date, section, accident time, accident place and nature of accident are
 * optional. Kept free of JavaFX so it is directly unit-testable.
 */
public final class NewCaseForm {

    /** Maximum length enforced by the backend FIR value object for firNumber/policeStation. */
    static final int MAX_FIR_TEXT_LENGTH = 100;

    private NewCaseForm() {
    }

    /** Read the editor text even when a DatePicker has not committed its value yet. */
    public static LocalDate dateFromEditor(String raw, Function<String, LocalDate> converter, String field) {
        if (isBlank(raw)) {
            return null;
        }
        try {
            LocalDate date = converter.apply(raw.trim());
            if (date == null) {
                throw new IllegalArgumentException();
            }
            return date;
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException(field + " must be a valid date.", ex);
        }
    }

    /**
     * Client-side checks mirroring the backend validation annotations. Returns user-facing
     * messages (empty when the input is valid); the backend remains the final authority.
     */
    public static List<String> problems(String firNumber, String policeStation,
                                        LocalDate accidentDate, String accidentTime) {
        List<String> problems = new ArrayList<>();
        checkFirText(problems, firNumber, "FIR number");
        checkFirText(problems, policeStation, "Police station");
        if (accidentDate == null) {
            problems.add("Accident date is required.");
        }
        if (!isBlank(accidentTime) && parseTimeOrNull(accidentTime) == null) {
            problems.add("Accident time must be a valid time (HH:mm).");
        }
        return problems;
    }

    /**
     * Builds the request DTO from validated dialog values, normalising blank optional text to
     * null so only meaningful fields are sent.
     */
    public static CreateCaseRequest build(String firNumber, LocalDate firDate, String policeStation,
                                          String section, LocalDate accidentDate, String accidentTime,
                                          String accidentPlace, String natureOfAccident) {
        return new CreateCaseRequest(
                trimToNull(firNumber),
                firDate,
                trimToNull(policeStation),
                trimToNull(section),
                accidentDate,
                parseTimeOrNull(accidentTime),
                trimToNull(accidentPlace),
                trimToNull(natureOfAccident));
    }

    private static void checkFirText(List<String> problems, String value, String field) {
        if (isBlank(value)) {
            problems.add(field + " is required.");
        } else if (value.trim().length() > MAX_FIR_TEXT_LENGTH) {
            problems.add(field + " must not exceed " + MAX_FIR_TEXT_LENGTH + " characters.");
        }
    }

    private static LocalTime parseTimeOrNull(String raw) {
        if (isBlank(raw)) {
            return null;
        }
        try {
            return LocalTime.parse(raw.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
