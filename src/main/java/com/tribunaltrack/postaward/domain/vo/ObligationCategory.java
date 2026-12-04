package com.tribunaltrack.postaward.domain.vo;

import java.util.Arrays;

/**
 * Post-award obligation categories justified by Annexure XIII clauses 34–41
 * (Decision B, docs/decisions/MACT_POST_AWARD_LIFECYCLE.md).
 *
 * <p>Each category carries the clause it derives from and the one responsible
 * party the project attributes it to (docs/LEGAL_PROCESS.md §5). The party is a
 * project mapping, not a statutory field: a category fixes who must act so a
 * caller cannot mis-tag an external duty as a Tribunal duty. Clause 39 splits
 * into two categories because it imposes separate duties on the Tribunal and on
 * the Investigating Officer.
 */
public enum ObligationCategory {

    /** Clause 34 — respondent/insurer deposit notice, interest and compliance report. */
    DEPOSIT_NOTICE_AND_COMPLIANCE(34, ObligationParty.INSURER_RESPONDENT),
    /** Clause 35 — mode of release determined by the Tribunal. */
    MODE_OF_RELEASE(35, ObligationParty.TRIBUNAL),
    /** Clause 36 — direction to protect the award (Form XIX annuity/fixed deposit). */
    AWARD_PROTECTION_DIRECTION(36, ObligationParty.TRIBUNAL),
    /** Clause 37 — computation summary (Form XV/XVI) and compliance summary (Form XVII). */
    COMPUTATION_AND_COMPLIANCE_SUMMARY(37, ObligationParty.TRIBUNAL),
    /** Clause 38 — compliance date, deposit verification, execution thresholds. */
    COMPLIANCE_DATE_AND_EXECUTION(38, ObligationParty.TRIBUNAL),
    /** Clause 39 — Tribunal sends a certified award copy to the criminal court. */
    AWARD_COPY_TO_CRIMINAL_COURT(39, ObligationParty.TRIBUNAL),
    /** Clause 39 — Investigating Officer submits DAR/award copies to the criminal court. */
    IO_COPY_TO_CRIMINAL_COURT(39, ObligationParty.INVESTIGATING_OFFICER),
    /** Clause 40 — Tribunal sends the award copy to the State Legal Services Authority. */
    AWARD_COPY_TO_SLSA(40, ObligationParty.TRIBUNAL),
    /** Clause 41 — chronological award register / record-keeping. */
    AWARD_REGISTER_RECORD_KEEPING(41, ObligationParty.TRIBUNAL);

    private final int annexureClause;
    private final ObligationParty responsibleParty;

    ObligationCategory(int annexureClause, ObligationParty responsibleParty) {
        this.annexureClause = annexureClause;
        this.responsibleParty = responsibleParty;
    }

    public int annexureClause() {
        return annexureClause;
    }

    public ObligationParty responsibleParty() {
        return responsibleParty;
    }

    public boolean tribunalControlled() {
        return responsibleParty.tribunalControlled();
    }

    public static ObligationCategory of(String name) {
        return Arrays.stream(values())
                .filter(value -> value.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown obligation category: " + name));
    }
}
