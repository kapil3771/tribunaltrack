package com.tribunaltrack.forms.domain.model;

import java.time.Instant;

/** Immutable lock applied when a statutory form is submitted. */
public record FormLock(Instant lockedAt, Long lockedBy) {
    public FormLock {
        if (lockedAt == null || lockedBy == null) {
            throw new IllegalArgumentException("Form lock requires timestamp and user");
        }
    }
}
