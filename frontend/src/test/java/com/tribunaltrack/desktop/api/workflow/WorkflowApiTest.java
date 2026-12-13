package com.tribunaltrack.desktop.api.workflow;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.workflow.dto.ComplianceRecord;
import com.tribunaltrack.desktop.api.workflow.dto.DeadlineRecord;
import com.tribunaltrack.desktop.api.workflow.dto.WorkflowStatusRecord;
import com.tribunaltrack.desktop.config.AppConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkflowApiTest {

    private static final String WORKFLOW_JSON = "{\"caseId\":7,\"status\":\"REGISTERED\"}";

    private static final String DEADLINES_JSON = "[" +
            "{\"id\":5,\"milestone\":\"DAR\",\"basis\":\"ACCIDENT_DATE\",\"legalReference\":\"MV Act s.160\"," +
            "\"originalDueDate\":\"2026-03-01\",\"dueDate\":\"2026-03-15\",\"actualDate\":null," +
            "\"delayStatus\":\"PENDING\",\"urgency\":\"RED\"}," +
            "{\"id\":6,\"milestone\":\"IAR\",\"basis\":\"FAR_DATE\",\"legalReference\":\"s.159\"," +
            "\"originalDueDate\":\"2026-02-01\",\"dueDate\":\"2026-02-20\",\"actualDate\":\"2026-02-10\"," +
            "\"delayStatus\":\"ON_TIME\",\"urgency\":null}]";

    private static final String COMPLIANCE_JSON = "[" +
            "{\"id\":9,\"milestone\":\"TRANSITION\",\"detail\":\"REGISTERED -> FAR_FILED\"," +
            "\"delayStatus\":\"ON_TIME\",\"recordedAt\":\"2026-02-10T08:15:00Z\"}]";

    private static final String PROBLEM_JSON =
            "{\"title\":\"Forbidden\",\"status\":403,\"detail\":\"Missing authority\"}";
    private static final String UNAUTHORIZED_JSON =
            "{\"title\":\"Unauthorized\",\"status\":401,\"detail\":\"Session expired\"}";

    private HttpServer server;
    private WorkflowApi api;
    private volatile String lastAuthorization;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1", this::handle);
        server.start();
        AppConfig config = new AppConfig("http://127.0.0.1:" + server.getAddress().getPort());
        api = new WorkflowApi(new ApiClient(config));
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        lastAuthorization = exchange.getRequestHeaders().getFirst("Authorization");
        String path = exchange.getRequestURI().getPath();

        if (path.equals("/api/v1/cases/7/workflow")) {
            respond(exchange, 200, WORKFLOW_JSON);
        } else if (path.equals("/api/v1/cases/7/deadlines")) {
            respond(exchange, 200, DEADLINES_JSON);
        } else if (path.equals("/api/v1/cases/7/workflow/compliance")) {
            respond(exchange, 200, COMPLIANCE_JSON);
        } else if (path.equals("/api/v1/cases/9/deadlines")
                || path.equals("/api/v1/cases/9/workflow/compliance")) {
            respond(exchange, 200, "[]");
        } else if (path.equals("/api/v1/cases/401/deadlines")) {
            respond(exchange, 401, UNAUTHORIZED_JSON);
        } else {
            respond(exchange, 403, PROBLEM_JSON);
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Test
    void getWorkflowParsesFieldsAndSendsBearerToken() throws Exception {
        WorkflowStatusRecord record = api.getWorkflow(7L, "token-123");

        assertEquals(7L, record.caseId());
        assertEquals("REGISTERED", record.status());
        assertEquals("Bearer token-123", lastAuthorization);
    }

    @Test
    void listDeadlinesParsesEveryField() throws Exception {
        List<DeadlineRecord> deadlines = api.listDeadlines(7L, "token");

        assertEquals(2, deadlines.size());
        DeadlineRecord first = deadlines.get(0);
        assertEquals(5L, first.id());
        assertEquals("DAR", first.milestone());
        assertEquals("ACCIDENT_DATE", first.basis());
        assertEquals("MV Act s.160", first.legalReference());
        assertEquals(LocalDate.of(2026, 3, 1), first.originalDueDate());
        assertEquals(LocalDate.of(2026, 3, 15), first.dueDate());
        assertNull(first.actualDate());
        assertEquals("PENDING", first.delayStatus());
        assertEquals("RED", first.urgency());

        DeadlineRecord second = deadlines.get(1);
        assertEquals(LocalDate.of(2026, 2, 10), second.actualDate());
        assertNull(second.urgency());
    }

    @Test
    void listComplianceParsesTimestamp() throws Exception {
        List<ComplianceRecord> history = api.listCompliance(7L, "token");

        assertEquals(1, history.size());
        ComplianceRecord record = history.get(0);
        assertEquals(9L, record.id());
        assertEquals("TRANSITION", record.milestone());
        assertEquals("REGISTERED -> FAR_FILED", record.detail());
        assertEquals(Instant.parse("2026-02-10T08:15:00Z"), record.recordedAt());
    }

    @Test
    void emptyArraysReturnEmptyLists() throws Exception {
        assertTrue(api.listDeadlines(9L, "token").isEmpty());
        assertTrue(api.listCompliance(9L, "token").isEmpty());
    }

    @Test
    void forbiddenResponseIsSurfacedAsApiException() {
        ApiException error = assertThrows(ApiException.class, () -> api.getWorkflow(999L, "token"));

        assertEquals(403, error.statusCode());
        assertTrue(!error.isUnauthorized());
    }

    @Test
    void unauthorizedResponseIsFlaggedForSessionInvalidation() {
        ApiException error = assertThrows(ApiException.class, () -> api.listDeadlines(401L, "token"));

        assertTrue(error.isUnauthorized());
    }
}
