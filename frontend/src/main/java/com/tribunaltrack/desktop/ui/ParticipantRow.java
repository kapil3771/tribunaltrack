package com.tribunaltrack.desktop.ui;

import java.time.Instant;
import java.util.List;

/** View-model joining a case person with the stakeholder roles held on that case. */
public record ParticipantRow(
        Long personId,
        String name,
        List<String> roles,
        String mobile,
        String email,
        String address,
        String aadhaarMasked,
        String pan,
        String verificationStatus,
        Instant verifiedAt) {

    public ParticipantRow {
        roles = roles == null ? List.of() : List.copyOf(roles);
    }

    /** Only a verified record may back an owner/claimant assignment or account activation. */
    public boolean isVerified() {
        return "VERIFIED".equalsIgnoreCase(verificationStatus);
    }
}
