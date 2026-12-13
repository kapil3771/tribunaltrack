package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.cases.dto.CreateCaseRequest;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NewCaseFormTest {

    private final LocalDate accidentDate = LocalDate.of(2026, 3, 2);

    @Test
    void typedAccidentDateIsIncludedInCreateRequestWithoutCalendarSelection() {
        DateTimeFormatter format = DateTimeFormatter.ofPattern("dd/MM/uuuu")
                .withResolverStyle(ResolverStyle.STRICT);
        LocalDate typedDate = NewCaseForm.dateFromEditor(" 24/10/2026 ",
                text -> LocalDate.parse(text, format), "Accident date");
        assertTrue(NewCaseForm.problems("SYNTHETIC", "SYNTHETIC", typedDate, "").isEmpty());
        assertEquals(LocalDate.of(2026, 10, 24), NewCaseForm.build("SYNTHETIC", null,
                "SYNTHETIC", null, typedDate, "", null, "INJURY").accidentDate());
    }

    @Test
    void invalidTypedDateCannotFallBackToAnEarlierSelection() {
        DateTimeFormatter format = DateTimeFormatter.ofPattern("dd/MM/uuuu")
                .withResolverStyle(ResolverStyle.STRICT);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> NewCaseForm.dateFromEditor("31/02/2026",
                        text -> LocalDate.parse(text, format), "Accident date"));
        assertEquals("Accident date must be a valid date.", error.getMessage());
    }

    @Test
    void clearingAnOptionalFirDateKeepsItAbsent() {
        assertNull(NewCaseForm.dateFromEditor(" ", text -> { throw new AssertionError(); }, "FIR date"));
    }

    @Test
    void requiredFieldsAreReportedWhenBlank() {
        List<String> problems = NewCaseForm.problems("  ", "", null, "");

        assertEquals(3, problems.size());
        assertTrue(problems.contains("FIR number is required."));
        assertTrue(problems.contains("Police station is required."));
        assertTrue(problems.contains("Accident date is required."));
    }

    @Test
    void overLongFirTextIsRejected() {
        String tooLong = "X".repeat(NewCaseForm.MAX_FIR_TEXT_LENGTH + 1);

        List<String> problems = NewCaseForm.problems(tooLong, "Sadar", accidentDate, "");

        assertEquals(List.of("FIR number must not exceed 100 characters."), problems);
    }

    @Test
    void invalidAccidentTimeIsRejectedAndValidTimeAccepted() {
        assertTrue(NewCaseForm.problems("FIR", "Sadar", accidentDate, "half past nine")
                .contains("Accident time must be a valid time (HH:mm)."));
        assertTrue(NewCaseForm.problems("FIR", "Sadar", accidentDate, "09:30").isEmpty());
        assertTrue(NewCaseForm.problems("FIR", "Sadar", accidentDate, "").isEmpty());
    }

    @Test
    void validInputHasNoProblems() {
        assertTrue(NewCaseForm.problems("FIR/2026/0009", "Sadar", accidentDate, "09:30").isEmpty());
    }

    @Test
    void buildTrimsTextNormalisesBlanksAndParsesTime() {
        CreateCaseRequest request = NewCaseForm.build(
                "  FIR/2026/0009 ", null, " Sadar ", "   ", accidentDate, "09:30", "", null);

        assertEquals("FIR/2026/0009", request.firNumber());
        assertEquals("Sadar", request.policeStation());
        assertNull(request.section());
        assertNull(request.accidentPlace());
        assertNull(request.natureOfAccident());
        assertEquals(accidentDate, request.accidentDate());
        assertEquals(LocalTime.of(9, 30), request.accidentTime());
    }
}
