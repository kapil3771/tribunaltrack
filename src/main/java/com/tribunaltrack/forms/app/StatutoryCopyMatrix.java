package com.tribunaltrack.forms.app;

import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import java.util.List;
import java.util.Map;

/**
 * Documented statutory copy recipients per form (output of
 * {@code docs/FORM_RESPONSIBILITY_MATRIX.md}). Each target names the printed
 * recipient and, when the application has a matching authenticated participant
 * kind, that participant role. A target without an internal role can only be
 * recorded as an external recipient awaiting out-of-band delivery.
 */
public final class StatutoryCopyMatrix {

    /** A documented copy recipient with an optional matching participant role. */
    public record CopyTarget(String label, ParticipantRole internalRole) {
    }

    private static final List<CopyTarget> NONE = List.of();

    private static final Map<FormNumber, List<CopyTarget>> TARGETS = Map.ofEntries(
            Map.entry(FormNumber.I, List.of(
                    new CopyTarget("Victim(s)", ParticipantRole.CLAIMANT),
                    new CopyTarget("Insurance Company", ParticipantRole.INSURER),
                    new CopyTarget("State Legal Services Authority (SLSA)", ParticipantRole.SLSA))),
            // Form II is a rights notice the IO hands over to the victim/family;
            // it is a delivery target even though the printed form carries no
            // explicit "Copy to" line.
            Map.entry(FormNumber.II, List.of(
                    new CopyTarget("Victim(s)", ParticipantRole.CLAIMANT))),
            Map.entry(FormNumber.III, List.of(
                    new CopyTarget("Victim(s)", ParticipantRole.CLAIMANT),
                    new CopyTarget("Insurance Company", ParticipantRole.INSURER))),
            Map.entry(FormNumber.IV, List.of(
                    new CopyTarget("Victim(s)", ParticipantRole.CLAIMANT),
                    new CopyTarget("Insurance Company", ParticipantRole.INSURER))),
            Map.entry(FormNumber.V, List.of(
                    new CopyTarget("Victim(s)", ParticipantRole.CLAIMANT),
                    new CopyTarget("Insurance Company", ParticipantRole.INSURER),
                    new CopyTarget("State Legal Services Authority (SLSA)", ParticipantRole.SLSA))),
            Map.entry(FormNumber.VI, List.of(
                    new CopyTarget("Insurance Company", ParticipantRole.INSURER),
                    new CopyTarget("State Legal Services Authority (SLSA)", ParticipantRole.SLSA))),
            Map.entry(FormNumber.VIA, List.of(
                    new CopyTarget("Child Welfare Committee", null),
                    new CopyTarget("State Legal Services Authority (SLSA)", ParticipantRole.SLSA))),
            Map.entry(FormNumber.VII, List.of(
                    new CopyTarget("Victim(s)/claimant(s)", ParticipantRole.CLAIMANT),
                    new CopyTarget("Driver", null),
                    new CopyTarget("Owner", ParticipantRole.OWNER),
                    new CopyTarget("Insurance Company", ParticipantRole.INSURER),
                    new CopyTarget("State Legal Services Authority (SLSA)", ParticipantRole.SLSA))));

    private StatutoryCopyMatrix() {
    }

    /** Documented copy recipients for a form; empty when the source states none. */
    public static List<CopyTarget> forForm(FormNumber formNumber) {
        return formNumber == null ? NONE : TARGETS.getOrDefault(formNumber, NONE);
    }
}
