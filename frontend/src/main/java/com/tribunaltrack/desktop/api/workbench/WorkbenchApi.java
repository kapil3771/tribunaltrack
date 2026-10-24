package com.tribunaltrack.desktop.api.workbench;

import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.cases.dto.CaseRecord;
import com.tribunaltrack.desktop.api.compensation.CompensationApi;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Typed read adapters for live-authorized work queues and the case projection. */
public final class WorkbenchApi {
    public record Link(Long caseId, String section, Long resourceId, String formNumber,
            Integer versionNumber, Long policyId) {}
    public record Action(String key, String queue, String title, String state, String reason,
            LocalDate dueDate, Link link) {}
    public record RecordRow(String key, String kind, String label, String state, String detail,
            String occurredOn, String actor, Link link) {}
    public record Section(String key, String label, String unavailableReason, List<RecordRow> records) {
        @Override public String toString() { return label; }
    }
    public record Metric(String label, List<String> recordKeys) {}
    public record TimelineEvent(String key, String label, Instant timestamp, LocalDate date,
            String actor, String detail, Link link) {}
    public record AwardView(CompensationApi.Award award, CompensationApi.Computation computation,
            CompensationApi.Review latestReview, CompensationApi.Finance finance) {
        @Override public String toString() { return "Award #" + award.id() + " · " + award.status() + " · revision " + award.draftRevision(); }
    }
    public record Tower(CaseRecord caseRecord, String registeredBy, String accessSummary,
            String closureBasis, Instant closedAt, String closureEvidence, List<String> activeStays,
            List<Action> actions, List<Section> sections, List<TimelineEvent> timeline,
            List<Metric> metrics, List<AwardView> awards, Instant loadedAt, List<String> limitations) {}
    public record WorkItem(String key, String queue, Long caseId, String caseReference,
            String title, String state, String reason, LocalDate dueDate, Link link) {}
    public record QueueSummary(String key, int total, int available, int blocked, int overdue) {}
    public record MyWork(String username, String role, List<CaseRecord> cases,
            List<WorkItem> items, List<QueueSummary> queues, Instant loadedAt, List<String> limitations) {}

    private final ApiClient client;
    public WorkbenchApi(ApiClient client) { this.client = client; }
    public MyWork mine(String token) throws ApiException { return client.getJson("/api/v1/work/me", MyWork.class, token); }
    public Tower tower(long caseId, String token) throws ApiException {
        return client.getJson("/api/v1/cases/" + caseId + "/control-tower", Tower.class, token);
    }
}
