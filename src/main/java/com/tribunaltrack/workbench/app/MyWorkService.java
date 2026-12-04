package com.tribunaltrack.workbench.app;

import com.tribunaltrack.caseregistry.api.dto.CaseResponse;
import com.tribunaltrack.caseregistry.app.CaseRegistrationService;
import com.tribunaltrack.forms.app.FormCopyService;
import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.workbench.api.dto.WorkbenchDtos.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Queues derived from authorized persisted cases, copies, prerequisites and account exceptions. */
@Service
public class MyWorkService {
    private final WorkbenchAuthorization authorization;
    private final CaseRegistrationService cases;
    private final CaseControlTowerService tower;
    private final FormCopyService copies;
    private final UserAdminService users;
    public MyWorkService(WorkbenchAuthorization authorization, CaseRegistrationService cases,
            CaseControlTowerService tower, FormCopyService copies, UserAdminService users) {
        this.authorization = authorization; this.cases = cases; this.tower = tower;
        this.copies = copies; this.users = users;
    }

    @Transactional(readOnly = true)
    public MyWork load() {
        var current = authorization.current();
        List<CaseResponse> accessible = current.has("CASE_READ")
                ? cases.listCases().stream().map(CaseResponse::from).toList() : List.of();
        List<WorkItem> items = new ArrayList<>();
        for (var entity : accessible) {
            var projection = tower.load(entity.id());
            for (var action : projection.actions()) items.add(new WorkItem(entity.id() + ":" + action.key(),
                    action.queue(), entity.id(), entity.firNumber() + " · " + entity.policeStation(),
                    action.title(), action.state(), action.reason(), action.dueDate(), action.link()));
            if ("TRIBUNAL_CLERK".equals(current.principal().roleName()))
                for (var section : projection.sections()) if ("PROCEEDINGS".equals(section.key()))
                    for (var record : section.records()) if (pendingProceeding(record, current))
                        items.add(new WorkItem(entity.id() + ":PROCEEDING:" + record.key(), "Proceedings", entity.id(),
                                entity.firNumber() + " · " + entity.policeStation(), "Review " + record.label(), "REVIEW_REQUIRED",
                                "Recorded " + record.kind() + " is " + record.state() + ". " + record.detail(), null, record.link()));
        }
        if (current.has("FORM_COPY_READ")) for (var view : copies.listForRecipient()) {
            var copy = view.copy();
            if (copy.acknowledgedAt() != null) continue;
            boolean delivered = Set.of("DELIVERED", "ACKNOWLEDGED").contains(copy.status().name());
            String reason = delivered ? "A delivered copy is addressed to your account; acknowledgement is not recorded"
                    : Objects.toString(copy.lastError(), "Copy is " + copy.status() + "; download and acknowledgement require delivered state");
            items.add(new WorkItem("COPY:" + copy.id(), "Received copies", copy.caseId(), view.caseReference(),
                    "Read Form " + view.formNumber() + " copy #" + copy.id(), delivered ? "AVAILABLE" : "BLOCKED", reason, null,
                    CaseControlTowerService.link(copy.caseId(), "RECEIVED_COPIES", copy.id())));
        }
        if ("ADMIN".equals(current.principal().roleName()) && current.has("USER_READ"))
            for (var user : users.listUsers()) if (!user.isEnabled() || user.isLocked())
                items.add(new WorkItem("ACCOUNT:" + user.id(), "Operations", null, "Administration",
                        "Review account " + user.username().value(), "REVIEW_REQUIRED",
                        (!user.isEnabled() ? "Disabled" : "Enabled") + (user.isLocked() ? " · locked" : ""),
                        null, CaseControlTowerService.link(null, "ADMIN", user.id())));
        items.sort(Comparator.comparing((WorkItem w) -> !overdue(w))
                .thenComparing(WorkItem::dueDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(w -> "BLOCKED".equals(w.state())).thenComparing(WorkItem::key));
        Map<String, List<WorkItem>> groups = new LinkedHashMap<>();
        items.forEach(w -> groups.computeIfAbsent(w.queue(), unused -> new ArrayList<>()).add(w));
        List<QueueSummary> queues = groups.entrySet().stream().map(e -> new QueueSummary(e.getKey(), e.getValue().size(),
                (int) e.getValue().stream().filter(w -> "AVAILABLE".equals(w.state())).count(),
                (int) e.getValue().stream().filter(w -> "BLOCKED".equals(w.state())).count(),
                (int) e.getValue().stream().filter(MyWorkService::overdue).count())).toList();
        return new MyWork(current.principal().username(), current.principal().roleName(), List.copyOf(accessible),
                List.copyOf(items), queues, Instant.now(), List.of(
                        "Queues are derived from stored records and current permissions; they are not a separate legal task register.",
                        "Only recorded due dates create overdue alerts. Unspecified deadlines remain unspecified.",
                        "Historical copies addressed to your account remain recipient-scoped; opening a case separately rechecks current assignment."));
    }
    private static boolean pendingProceeding(RecordRow record, WorkbenchAuthorization.Access current) {
        return switch (record.kind()) {
            case "HEARING" -> current.has("HEARING_MANAGE") && "SCHEDULED".equals(record.state());
            case "ORDER" -> current.has("ORDER_MANAGE") && Set.of("DRAFT", "PRONOUNCED").contains(record.state());
            case "NOTICE" -> current.has("NOTICE_MANAGE") && Set.of("DRAFT", "ISSUED", "FAILED", "RETURNED_UNSERVED").contains(record.state());
            default -> false;
        };
    }
    private static boolean overdue(WorkItem w) { return w.dueDate() != null && w.dueDate().isBefore(LocalDate.now()); }
}
