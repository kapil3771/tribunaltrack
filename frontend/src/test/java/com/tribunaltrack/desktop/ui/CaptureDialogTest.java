package com.tribunaltrack.desktop.ui;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class CaptureDialogTest {
    @Test void keepsOptionalUnknownValuesNullAndRequiresMandatoryText() {
        assertNull(CaptureDialog.parse(CaptureDialog.Field.text("x", "Optional", false), " "));
        assertThrows(IllegalArgumentException.class,
                () -> CaptureDialog.parse(CaptureDialog.Field.text("x", "Name", true), " "));
    }
    @Test void validatesIntegerWithoutSilentTruncation() {
        var field = CaptureDialog.Field.integer("age", "Age", false);
        assertEquals(34, CaptureDialog.parse(field, "34"));
        for (String input : new String[]{"-1", "1.5", "bad", "2147483648"})
            assertThrows(IllegalArgumentException.class, () -> CaptureDialog.parse(field, input));
    }
    @Test void preservesDecimalAmountsAndRejectsNegativeOrInvalidInput() {
        var field = CaptureDialog.Field.money("expenses", "Expenses", false);
        assertEquals(new BigDecimal("1250.75"), CaptureDialog.parse(field, "1250.75"));
        assertNull(CaptureDialog.parse(field, ""));
        assertThrows(IllegalArgumentException.class, () -> CaptureDialog.parse(field, "-0.01"));
        assertThrows(IllegalArgumentException.class, () -> CaptureDialog.parse(field, "NaN"));
    }
    @Test void snapshotsDatesAsIsoAndMatchesDeserializedIdentifiers() {
        record Source(Long vehicleId, LocalDate preparationDate, String fieldRetained) {}
        Map<String,Object> snapshot = CaptureDialog.snapshot(new Source(3L, LocalDate.of(2026,10,23), "existing"));
        assertEquals("2026-10-23", snapshot.get("preparationDate"));
        assertEquals("existing", snapshot.get("fieldRetained"));
        assertTrue(CaptureDialog.sameValue(3L, 3));
        assertFalse(CaptureDialog.sameValue(3L, 4));
        assertFalse(CaptureDialog.sameValue(3L, "3"));
    }
}
