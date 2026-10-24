package com.tribunaltrack.workbench.api.dto;

import com.tribunaltrack.caseregistry.api.dto.CaseResponse;
import com.tribunaltrack.compensation.api.dto.AwardResponse;
import com.tribunaltrack.compensation.api.dto.CompensationResponse;
import com.tribunaltrack.compensation.app.AwardWorkspaceService.Finance;
import com.tribunaltrack.compensation.domain.repository.AwardWorkspaceRecords.Review;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Read projections of existing records. Queue rows and availability are derived, never persisted tasks. */
public final class WorkbenchDtos {
    private WorkbenchDtos() {}
    public record Link(Long caseId, String section, Long resourceId, String formNumber,
            Integer versionNumber, Long policyId) {}
    public record Action(String key, String queue, String title, String state, String reason,
            LocalDate dueDate, Link link) {}
    public record RecordRow(String key, String kind, String label, String state, String detail,
            String occurredOn, String actor, Link link) {}
    public record Section(String key, String label, String unavailableReason, List<RecordRow> records) {}
    public record Metric(String label, List<String> recordKeys) {}
    public record TimelineEvent(String key, String label, Instant timestamp, LocalDate date,
            String actor, String detail, Link link) {}
    public record AwardView(AwardResponse award, CompensationResponse computation,
            Review latestReview, Finance finance) {}
    public record Tower(CaseResponse caseRecord, String registeredBy, String accessSummary,
            String closureBasis, Instant closedAt, String closureEvidence, List<String> activeStays,
            List<Action> actions, List<Section> sections, List<TimelineEvent> timeline,
            List<Metric> metrics, List<AwardView> awards, Instant loadedAt, List<String> limitations) {}
    public record WorkItem(String key, String queue, Long caseId, String caseReference,
            String title, String state, String reason, LocalDate dueDate, Link link) {}
    public record QueueSummary(String key, int total, int available, int blocked, int overdue) {}
    public record MyWork(String username, String role, List<CaseResponse> cases,
            List<WorkItem> items, List<QueueSummary> queues, Instant loadedAt, List<String> limitations) {}
}
