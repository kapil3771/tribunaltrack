package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.cases.dto.CaseRecord;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CaseFilterTest {

    private final CaseRecord registered = new CaseRecord(
            1L, "FIR/2026/0001", LocalDate.of(2026, 1, 5), "Civil Lines", "166 MV Act",
            LocalDate.of(2026, 1, 3), LocalTime.of(9, 30), "NH-44 near Km 12", "HEAD_ON", "REGISTERED");
    private final CaseRecord awarded = new CaseRecord(
            2L, "FIR/2026/0002", LocalDate.of(2026, 2, 11), "Kotwali", "134A MV Act",
            LocalDate.of(2026, 2, 9), LocalTime.of(18, 45), "Ring Road Junction", "REAR_END", "AWARDED");
    private final List<CaseRecord> cases = List.of(registered, awarded);

    @Test
    void noFiltersReturnsEverything() {
        assertEquals(2, CaseFilter.apply(cases, "", CaseFilter.ALL_STATUSES).size());
        assertEquals(2, CaseFilter.apply(cases, "   ", null).size());
    }

    @Test
    void matchesAcrossSearchableFieldsCaseInsensitively() {
        assertEquals(1, CaseFilter.apply(cases, "kotwali", CaseFilter.ALL_STATUSES).size());
        assertEquals(1, CaseFilter.apply(cases, "166", CaseFilter.ALL_STATUSES).size());
        assertEquals(1, CaseFilter.apply(cases, "NH-44", CaseFilter.ALL_STATUSES).size());
        assertEquals(1, CaseFilter.apply(cases, "head_on", CaseFilter.ALL_STATUSES).size());
        assertEquals(1, CaseFilter.apply(cases, "civil lines", CaseFilter.ALL_STATUSES).size());
    }

    @Test
    void statusFilterIsExactAndCombinableWithSearch() {
        assertEquals(1, CaseFilter.apply(cases, "", "REGISTERED").size());
        assertEquals(1, CaseFilter.apply(cases, "FIR/2026/0002", "AWARDED").size());
        assertEquals(0, CaseFilter.apply(cases, "Civil Lines", "AWARDED").size());
    }

    @Test
    void noMatchReturnsEmptyAndNullInputIsSafe() {
        assertEquals(0, CaseFilter.apply(cases, "no-such-case", CaseFilter.ALL_STATUSES).size());
        assertEquals(0, CaseFilter.apply(null, "x", CaseFilter.ALL_STATUSES).size());
    }
}
