package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.cases.dto.CaseRecord;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CaseRegistryControllerTest {

    @Test
    void createdCaseIdReturnsResponseId() {
        CaseRecord created = new CaseRecord(
                42L, "FIR/2026/0009", LocalDate.of(2026, 3, 1), "Sadar", "166 MV Act",
                LocalDate.of(2026, 3, 2), null, "NH-44", "INJURY", "REGISTERED");

        assertEquals(42L, CaseRegistryController.createdCaseId(created));
    }

    @Test
    void createdCaseIdIsNullSafe() {
        assertNull(CaseRegistryController.createdCaseId(null));
    }
}
