package com.tribunaltrack.retention.domain;

/** What an approved retention policy instructs for a category of records. */
public enum RetentionAction {
    /** No action: policy disabled or the category has no approved period. */
    NONE,
    /** Move to the archive abstraction; nothing is destroyed. */
    ARCHIVE
}
