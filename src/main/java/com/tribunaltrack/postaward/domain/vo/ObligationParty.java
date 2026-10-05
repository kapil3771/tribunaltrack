package com.tribunaltrack.postaward.domain.vo;

/**
 * Who must perform a post-award duty (Decision B, docs/decisions/
 * MACT_POST_AWARD_LIFECYCLE.md). {@link #TRIBUNAL} marks a duty the Tribunal
 * controls; every other value is an external actor whose performance must be
 * evidenced before it is recorded complete.
 */
public enum ObligationParty {
    TRIBUNAL,
    INVESTIGATING_OFFICER,
    INSURER_RESPONDENT,
    OWNER_DRIVER,
    BANK,
    SLSA,
    OTHER;

    /** Whether this party is the Tribunal itself (internal, not a third party). */
    public boolean tribunalControlled() {
        return this == TRIBUNAL;
    }
}
