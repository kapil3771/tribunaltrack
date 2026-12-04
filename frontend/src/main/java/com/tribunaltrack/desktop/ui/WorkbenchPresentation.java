package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.workbench.WorkbenchApi.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Pure presentation rules; authorization and every financial value remain server-owned. */
final class WorkbenchPresentation {
    private WorkbenchPresentation() {}
    static boolean matches(WorkItem item, String queue, String state, String query, LocalDate today) {
        if (queue != null && !"All work".equals(queue) && !queue.equals(item.queue())) return false;
        if ("Overdue".equals(state) && (item.dueDate() == null || !item.dueDate().isBefore(today))) return false;
        if (state != null && !Set.of("All states", "Overdue").contains(state) && !state.equals(label(item.state()))) return false;
        String haystack = String.join(" ", Objects.toString(item.caseReference(), ""), item.title(), item.reason(), item.queue()).toLowerCase(Locale.ROOT);
        return query == null || haystack.contains(query.strip().toLowerCase(Locale.ROOT));
    }
    static List<RecordRow> recordsFor(Tower tower, Metric metric) {
        Set<String> keys = Set.copyOf(metric.recordKeys());
        return tower.sections().stream().flatMap(s -> s.records().stream()).filter(r -> keys.contains(r.key())).toList();
    }
    static String date(TimelineEvent event) {
        if (event.timestamp() != null) return DateTimeFormatter.ofPattern("dd MMM uuuu HH:mm:ss z")
                .withZone(ZoneId.systemDefault()).format(event.timestamp());
        return event.date() == null ? "UNKNOWN" : event.date() + " · date only";
    }
    static String label(String raw) {
        if (raw == null || raw.isBlank()) return "UNKNOWN";
        String text = raw.replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
    static String targetTab(Link link) {
        return switch (link.section()) {
            case "PARTICIPANTS", "ASSIGNMENTS" -> "Participants";
            case "VEHICLES" -> "Vehicles";
            case "INSURANCE" -> "Insurance";
            case "INVESTIGATION" -> "Accident Details";
            case "DOCUMENTS" -> "Documents";
            case "FORMS" -> "Forms";
            case "WORKFLOW" -> "Workflow & Deadlines";
            case "HEARINGS", "ORDERS", "NOTICES" -> "Tribunal proceedings";
            case "SCENARIOS", "AWARD", "FINANCE", "COMPLIANCE", "REPORTS" -> "Compensation & Awards";
            default -> "Control Tower";
        };
    }
}
