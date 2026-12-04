package com.tribunaltrack.desktop.ui;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Documented statutory copy recipients per form, transcribed from
 * {@code docs/FORM_RESPONSIBILITY_MATRIX.md}. Advisory only — it pre-fills the copy-routing dialog
 * so the recorded recipient matches the printed "Copy to …" line. It does not itself deliver or
 * authorize anything; the backend remains authoritative and external recipients have no delivery
 * channel yet.
 */
public final class StatutoryCopies {

    private static final Map<String, List<String>> BY_FORM = Map.ofEntries(
            Map.entry("I", List.of("Victim(s)", "Insurance Company", "State Legal Services Authority (SLSA)")),
            Map.entry("III", List.of("Victim(s)", "Insurance Company")),
            Map.entry("IV", List.of("Victim(s)", "Insurance Company")),
            Map.entry("V", List.of("Victim(s)", "Insurance Company", "State Legal Services Authority (SLSA)")),
            Map.entry("VI", List.of("Insurance Company", "State Legal Services Authority (SLSA)")),
            Map.entry("VIA", List.of("Child Welfare Committee", "State Legal Services Authority (SLSA)")),
            Map.entry("VII", List.of("Victim(s)/claimant(s)", "Driver", "Owner", "Insurance Company",
                    "State Legal Services Authority (SLSA)")));

    private StatutoryCopies() {
    }

    /** Documented copy recipients for the form, or an empty list when none are stated. */
    public static List<String> recipients(String formNumber) {
        if (formNumber == null || formNumber.isBlank()) {
            return List.of();
        }
        return BY_FORM.getOrDefault(formNumber.trim().toUpperCase(Locale.ROOT), List.of());
    }
}
