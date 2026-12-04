package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.cases.dto.CaseRecord;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Client-side filtering for the case registry. The backend list endpoint
 * ({@code GET /api/v1/cases}) returns the full array and supports no query parameters, so
 * all search/filter behaviour here operates on the already-loaded list.
 */
public final class CaseFilter {

    public static final String ALL_STATUSES = "All statuses";

    private CaseFilter() {
    }

    public static List<CaseRecord> apply(List<CaseRecord> cases, String query, String status) {
        if (cases == null || cases.isEmpty()) {
            return List.of();
        }
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String statusFilter = (status == null || status.isBlank() || ALL_STATUSES.equals(status)) ? null : status;

        return cases.stream()
                .filter(record -> statusFilter == null || statusFilter.equalsIgnoreCase(record.status()))
                .filter(record -> needle.isEmpty() || matches(record, needle))
                .collect(Collectors.toList());
    }

    private static boolean matches(CaseRecord record, String needle) {
        return contains(record.firNumber(), needle)
                || contains(record.policeStation(), needle)
                || contains(record.section(), needle)
                || contains(record.accidentPlace(), needle)
                || contains(record.natureOfAccident(), needle)
                || contains(record.status(), needle)
                || contains(record.id() == null ? null : String.valueOf(record.id()), needle);
    }

    private static boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }
}
