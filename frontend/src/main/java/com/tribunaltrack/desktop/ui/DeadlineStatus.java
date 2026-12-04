package com.tribunaltrack.desktop.ui;

import java.time.LocalDate;
import java.util.Locale;

/**
 * Read-only presentation of a statutory deadline's completion and urgency.
 *
 * <p>The backend {@code DelayStatus} ({@code PENDING}, {@code ON_TIME}, {@code DELAYED}) records
 * <em>completion only</em> — {@code PENDING} means the milestone has not been completed yet, not
 * that the deadline is on time. Urgency is a separate, backend-computed signal: the
 * {@code UrgencyTier} ({@code RED} when {@code dueDate} is before today and {@code actualDate} is
 * null, {@code YELLOW} within seven days, {@code GREEN} otherwise); completed deadlines carry no
 * urgency tier. These helpers translate the raw enum values into unambiguous labels and colours so
 * completion is never confused with urgency. Kept free of JavaFX so it is directly unit-testable.
 */
public final class DeadlineStatus {

    public static final String EMPTY = "—";

    private DeadlineStatus() {
    }

    /** Whether the deadline is incomplete and its due date has passed. */
    public static boolean isOverdue(LocalDate dueDate, LocalDate actualDate, LocalDate today) {
        return actualDate == null && dueDate != null && today != null && dueDate.isBefore(today);
    }

    /** Human label for the raw completion status ({@code DelayStatus}); never an urgency word. */
    public static String completionLabel(String delayStatus) {
        if (delayStatus == null || delayStatus.isBlank()) {
            return EMPTY;
        }
        return switch (delayStatus.trim().toUpperCase(Locale.ROOT)) {
            case "PENDING" -> "Not completed";
            case "ON_TIME" -> "Completed on time";
            case "DELAYED" -> "Completed late";
            default -> delayStatus.trim();
        };
    }

    /** Human label for the backend urgency tier; {@code RED} is the passed-deadline indicator. */
    public static String urgencyLabel(String urgency) {
        if (urgency == null || urgency.isBlank()) {
            return EMPTY;
        }
        return switch (urgency.trim().toUpperCase(Locale.ROOT)) {
            case "RED" -> "Deadline passed";
            case "YELLOW" -> "Due soon";
            case "GREEN" -> "On track";
            default -> urgency.trim();
        };
    }

    /**
     * Inline style (text colour) for the backend urgency tier, or an empty string when there is no
     * active urgency (blank tier / completed deadline). The readable {@link #urgencyLabel} always
     * accompanies the colour so urgency is never conveyed by colour alone.
     */
    public static String urgencyStyle(String urgency) {
        if (urgency == null || urgency.isBlank()) {
            return "";
        }
        return switch (urgency.trim().toUpperCase(Locale.ROOT)) {
            case "RED" -> "-fx-text-fill: #b3261e;";
            case "YELLOW" -> "-fx-text-fill: #9a6700;";
            case "GREEN" -> "-fx-text-fill: #1f7a4d;";
            default -> "";
        };
    }
}
