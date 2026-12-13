package com.tribunaltrack.desktop.ui;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deadline presentation: {@code DelayStatus} is a completion status only, while urgency is the
 * separate backend tier (RED = deadline passed, YELLOW = due within 7 days, GREEN = on track).
 * Completed deadlines carry no active urgency.
 */
class DeadlineStatusTest {

    @Test
    void incompletePastDueDeadlineIsOverdue() {
        LocalDate today = LocalDate.of(2026, 6, 1);
        assertTrue(DeadlineStatus.isOverdue(LocalDate.of(2026, 5, 20), null, today));
    }

    @Test
    void completedOrFutureDeadlineIsNotOverdue() {
        LocalDate today = LocalDate.of(2026, 6, 1);
        assertFalse(DeadlineStatus.isOverdue(LocalDate.of(2026, 5, 20), LocalDate.of(2026, 5, 25), today));
        assertFalse(DeadlineStatus.isOverdue(today.plusDays(1), null, today));
        assertFalse(DeadlineStatus.isOverdue(today, null, today));
    }

    @Test
    void completionLabelsAreExplicit() {
        assertEquals("Not completed", DeadlineStatus.completionLabel("PENDING"));
        assertEquals("Completed on time", DeadlineStatus.completionLabel("ON_TIME"));
        assertEquals("Completed late", DeadlineStatus.completionLabel("DELAYED"));
        assertEquals("—", DeadlineStatus.completionLabel(null));
        assertEquals("—", DeadlineStatus.completionLabel("   "));
    }

    @Test
    void completionStatusNeverUsesAnUrgencyWord() {
        List<String> completion = List.of(
                DeadlineStatus.completionLabel("PENDING"),
                DeadlineStatus.completionLabel("ON_TIME"),
                DeadlineStatus.completionLabel("DELAYED"));
        for (String label : completion) {
            assertFalse(label.equalsIgnoreCase("Deadline passed"), label);
            assertFalse(label.equalsIgnoreCase("Overdue"), label);
        }
    }

    @Test
    void urgencyLabelsMapRedYellowGreen() {
        assertEquals("Deadline passed", DeadlineStatus.urgencyLabel("RED"));
        assertEquals("Due soon", DeadlineStatus.urgencyLabel("YELLOW"));
        assertEquals("On track", DeadlineStatus.urgencyLabel("GREEN"));
    }

    @Test
    void urgencyLabelsAreCaseInsensitiveAndBlankSafe() {
        assertEquals("Deadline passed", DeadlineStatus.urgencyLabel(" red "));
        assertEquals("Due soon", DeadlineStatus.urgencyLabel("yellow"));
        assertEquals("—", DeadlineStatus.urgencyLabel(null));
        assertEquals("—", DeadlineStatus.urgencyLabel("   "));
    }

    @Test
    void urgencyStylesProvideRestrainedTextColours() {
        assertTrue(DeadlineStatus.urgencyStyle("RED").contains("#b3261e"));
        assertTrue(DeadlineStatus.urgencyStyle("YELLOW").contains("#9a6700"));
        assertTrue(DeadlineStatus.urgencyStyle("GREEN").contains("#1f7a4d"));
    }

    @Test
    void completedDeadlineHasNoActiveUrgency() {
        // The backend sends a null urgency tier for a completed deadline.
        assertEquals("—", DeadlineStatus.urgencyLabel(null));
        assertEquals("", DeadlineStatus.urgencyStyle(null));
        assertEquals("", DeadlineStatus.urgencyStyle(""));
    }
}
