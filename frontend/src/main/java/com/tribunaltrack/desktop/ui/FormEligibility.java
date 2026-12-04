package com.tribunaltrack.desktop.ui;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Advisory, client-side mirror of the backend statutory submitter policy
 * ({@code forms.app.FormSubmitterPolicy}). It narrows the form-number choices offered in the
 * submit dialog so the UI does not invite a submission the backend would reject.
 *
 * <p>The backend remains authoritative and re-validates every submission; this is a usability
 * control only. Unknown or unauthenticated roles map to no submittable forms (fail closed), and
 * Form XIX has no statutory submitter in any role.
 */
public final class FormEligibility {

    /** Canonical statutory order (Forms I–XX plus VIA). */
    private static final List<String> ALL_FORMS = List.of(
            "I", "II", "III", "IV", "V", "VI", "VIA", "VII", "VIII", "IX", "X", "XI",
            "XII", "XIII", "XIV", "XV", "XVI", "XVII", "XVIII", "XIX", "XX");

    private static final Map<String, Set<String>> BY_ROLE = Map.ofEntries(
            Map.entry("IO", Set.of("I", "II", "V", "VII", "VIII", "IX", "X", "XX")),
            Map.entry("TRIBUNAL_CLERK", Set.of("XIII", "XIV", "XV", "XVI", "XVII", "XVIII", "XX")),
            Map.entry("INSURANCE_OFFICER", Set.of("XI", "XIII", "XIV")),
            Map.entry("SLSA_REP", Set.of("XII")),
            Map.entry("OWNER", Set.of("III", "IV")),
            Map.entry("CLAIMANT", Set.of("VI", "VIA")));
    // ADMIN and every unknown role: no statutory submitter rights (fail closed).
    // XIX is intentionally absent everywhere: it is informational and has no submitter.

    private FormEligibility() {
    }

    /** Form numbers the given role may submit, in canonical order; empty when none/unknown. */
    public static List<String> submittableFormNumbers(String role) {
        if (role == null || role.isBlank()) {
            return List.of();
        }
        Set<String> allowed = BY_ROLE.get(role.trim().toUpperCase(Locale.ROOT));
        if (allowed == null) {
            return List.of();
        }
        return ALL_FORMS.stream().filter(allowed::contains).toList();
    }

    /** Whether the given role may submit the given form number. */
    public static boolean canSubmit(String role, String formNumber) {
        if (formNumber == null || formNumber.isBlank()) {
            return false;
        }
        return submittableFormNumbers(role).contains(formNumber.trim().toUpperCase(Locale.ROOT));
    }
}
