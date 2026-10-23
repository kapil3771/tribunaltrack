package com.tribunaltrack.desktop.api.workflow;

import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.workflow.dto.CloseCaseRequest;
import com.tribunaltrack.desktop.api.workflow.dto.ComplianceRecord;
import com.tribunaltrack.desktop.api.workflow.dto.CreateExtensionRequest;
import com.tribunaltrack.desktop.api.workflow.dto.DeadlineRecord;
import com.tribunaltrack.desktop.api.workflow.dto.DecideExtensionRequest;
import com.tribunaltrack.desktop.api.workflow.dto.ExtensionRecord;
import com.tribunaltrack.desktop.api.workflow.dto.ReviveCaseRequest;
import com.tribunaltrack.desktop.api.workflow.dto.TransitionRequest;
import com.tribunaltrack.desktop.api.workflow.dto.WorkflowStatusRecord;

import java.util.Arrays;
import java.util.List;

/**
 * Bindings for the case workflow and deadlines endpoints. Reads cover the workflow status,
 * statutory deadlines and compliance history; the writes are a legal workflow transition
 * ({@code POST /api/v1/cases/{caseId}/workflow/transitions}) and manual milestone recording
 * ({@code POST /api/v1/cases/{caseId}/workflow/transitions}), deadline-extension
 * requests/decisions, and reasoned case closure/revival. Compliance history is read-only here;
 * milestone records are system-generated (form submissions and workflow transitions).
 */
public final class WorkflowApi {

    private static final String CASES = "/api/v1/cases";

    private final ApiClient client;

    public WorkflowApi(ApiClient client) {
        this.client = client;
    }

    /** Current workflow status of a case. */
    public WorkflowStatusRecord getWorkflow(long caseId, String accessToken) throws ApiException {
        return client.getJson(CASES + "/" + caseId + "/workflow", WorkflowStatusRecord.class, accessToken);
    }

    /**
     * Advances a case to a legal successor status ({@code POST /api/v1/cases/{caseId}/workflow/transitions});
     * requires the {@code WORKFLOW_TRANSITION} authority. The backend is authoritative on which
     * transitions are legal and returns the resulting status.
     */
    public WorkflowStatusRecord transition(long caseId, TransitionRequest request, String accessToken)
            throws ApiException {
        return client.postJson(
                CASES + "/" + caseId + "/workflow/transitions", request,
                WorkflowStatusRecord.class, accessToken);
    }

    /**
     * Requests an extension for an IAR/DAR deadline ({@code POST /api/v1/cases/{caseId}/extensions});
     * requires the {@code EXTENSION_REQUEST} authority. The backend is authoritative: only IAR/DAR
     * deadlines may be extended and the requested date must be in the future and after the
     * deadline's current due date. Returns the created, still-PENDING extension.
     */
    public ExtensionRecord createExtension(long caseId, CreateExtensionRequest request, String accessToken)
            throws ApiException {
        return client.postJson(
                CASES + "/" + caseId + "/extensions", request,
                ExtensionRecord.class, accessToken);
    }

    /**
     * Records the Tribunal's decision on a pending extension request
     * ({@code PATCH /api/v1/cases/{caseId}/extensions/{id}}); requires the {@code EXTENSION_DECIDE}
     * authority. Approval extends the deadline to the requested date. The backend rejects a
     * decision on an extension that is no longer pending.
     */
    public ExtensionRecord decideExtension(long caseId, long extensionId,
                                           DecideExtensionRequest request, String accessToken)
            throws ApiException {
        return client.patchJson(
                CASES + "/" + caseId + "/extensions/" + extensionId, request,
                ExtensionRecord.class, accessToken);
    }

    /** Extension requests recorded for a case, most recent first (backend order). */
    public List<ExtensionRecord> listExtensions(long caseId, String accessToken) throws ApiException {
        ExtensionRecord[] result = client.getJson(
                CASES + "/" + caseId + "/extensions", ExtensionRecord[].class, accessToken);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }

    /**
     * Closes a case for a recorded basis and evidence/order reference
     * ({@code POST /api/v1/cases/{caseId}/closure}); requires the {@code WORKFLOW_TRANSITION}
     * authority. The backend enforces the basis-specific source state and any active appeal stay,
     * returning the resulting (CLOSED) status.
     */
    public WorkflowStatusRecord closeCase(long caseId, CloseCaseRequest request, String accessToken)
            throws ApiException {
        return client.postJson(
                CASES + "/" + caseId + "/closure", request,
                WorkflowStatusRecord.class, accessToken);
    }

    /**
     * Revives a closed case with the authorising order reference
     * ({@code POST /api/v1/cases/{caseId}/revival}); requires the {@code WORKFLOW_TRANSITION}
     * authority. The backend restores the exact pre-closure status; the returned status is that
     * restored status, not necessarily CLOSED's successor.
     */
    public WorkflowStatusRecord reviveCase(long caseId, ReviveCaseRequest request, String accessToken)
            throws ApiException {
        return client.postJson(
                CASES + "/" + caseId + "/revival", request,
                WorkflowStatusRecord.class, accessToken);
    }

    /** Statutory deadlines recorded for a case, in backend order. */
    public List<DeadlineRecord> listDeadlines(long caseId, String accessToken) throws ApiException {
        DeadlineRecord[] result = client.getJson(
                CASES + "/" + caseId + "/deadlines", DeadlineRecord[].class, accessToken);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }

    /** Compliance history recorded for a case, in backend order. */
    public List<ComplianceRecord> listCompliance(long caseId, String accessToken) throws ApiException {
        ComplianceRecord[] result = client.getJson(
                CASES + "/" + caseId + "/workflow/compliance", ComplianceRecord[].class, accessToken);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }

    public void recordMilestone(long caseId, String milestone, String detail, String token) throws ApiException {
        client.postJsonNoContent(CASES + "/" + caseId + "/workflow/milestones",
                java.util.Map.of("milestone", milestone, "detail", detail), token);
    }

    public com.tribunaltrack.desktop.api.documents.DocumentApi documents() {
        return new com.tribunaltrack.desktop.api.documents.DocumentApi(client);
    }
}
