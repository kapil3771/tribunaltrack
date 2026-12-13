package com.tribunaltrack.desktop.api.workflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.workflow.dto.CloseCaseRequest;
import com.tribunaltrack.desktop.api.workflow.dto.ReviveCaseRequest;
import com.tribunaltrack.desktop.api.workflow.dto.WorkflowStatusRecord;
import com.tribunaltrack.desktop.config.AppConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkflowApiClosureTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String CLOSURE_PATH = "/api/v1/cases/7/closure";
    private static final String REVIVAL_PATH = "/api/v1/cases/7/revival";
    private static final String CLOSED_JSON = "{\"caseId\":7,\"status\":\"CLOSED\"}";
    private static final String REVIVED_JSON = "{\"caseId\":7,\"status\":\"COMPLIANCE_VERIFIED\"}";

    private HttpServer server;
    private WorkflowApi api;
    private final AtomicReference<String> method = new AtomicReference<>();
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private volatile int responseStatus = 200;
    private volatile String responseBody = CLOSED_JSON;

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
        method.set(exchange.getRequestMethod());
        path.set(exchange.getRequestURI().getPath());
        authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
        contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
        requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));

        byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type",
                responseStatus >= 400 ? "application/problem+json" : "application/json");
        exchange.sendResponseHeaders(responseStatus, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Test
    void closeCasePostsJsonWithBearerTokenAndParsesStatus() throws Exception {
        WorkflowStatusRecord result = api.closeCase(7L,
                new CloseCaseRequest("COMPLIANCE_COMPLETED", "compliance report", "complied"), "tok-1");

        assertEquals("POST", method.get());
        assertEquals(CLOSURE_PATH, path.get());
        assertEquals("Bearer tok-1", authorization.get());
        assertTrue(contentType.get() != null && contentType.get().startsWith("application/json"));

        JsonNode sent = MAPPER.readTree(requestBody.get());
        assertEquals("COMPLIANCE_COMPLETED", sent.get("basis").asText());
        assertEquals("compliance report", sent.get("evidenceReference").asText());
        assertEquals("complied", sent.get("reason").asText());

        assertEquals(7L, result.caseId());
        assertEquals("CLOSED", result.status());
    }

    @Test
    void closeCaseOmitsBlankOptionalReason() throws Exception {
        api.closeCase(7L, new CloseCaseRequest("STAYED_ON_APPEAL", "stay order", "   "), "tok-1");

        JsonNode sent = MAPPER.readTree(requestBody.get());
        assertEquals("STAYED_ON_APPEAL", sent.get("basis").asText());
        assertFalse(sent.has("reason"));
    }

    @Test
    void reviveCasePostsJsonWithBearerTokenAndParsesRestoredStatus() throws Exception {
        responseBody = REVIVED_JSON;

        WorkflowStatusRecord result = api.reviveCase(7L,
                new ReviveCaseRequest("appeal order dated 2026-05-01"), "tok-1");

        assertEquals("POST", method.get());
        assertEquals(REVIVAL_PATH, path.get());
        assertEquals("Bearer tok-1", authorization.get());

        JsonNode sent = MAPPER.readTree(requestBody.get());
        assertEquals("appeal order dated 2026-05-01", sent.get("orderReference").asText());

        assertEquals("COMPLIANCE_VERIFIED", result.status());
    }

    @Test
    void invalidBasisIsSurfacedAsBadRequest() {
        responseStatus = 400;
        responseBody = "{\"title\":\"Validation Failed\",\"status\":400,"
                + "\"detail\":\"Unknown closure basis: BOGUS\"}";

        ApiException error = assertThrows(ApiException.class,
                () -> api.closeCase(7L, new CloseCaseRequest("BOGUS", "evidence", null), "tok-1"));

        assertEquals(400, error.statusCode());
        assertEquals("Unknown closure basis: BOGUS", error.userMessage());
    }

    @Test
    void unmetPrerequisiteIsSurfacedAsConflict() {
        responseStatus = 409;
        responseBody = "{\"title\":\"Workflow Gate Denied\",\"status\":409,"
                + "\"detail\":\"Compliance-completed closure requires the case to be COMPLIANCE_VERIFIED\"}";

        ApiException error = assertThrows(ApiException.class,
                () -> api.closeCase(7L,
                        new CloseCaseRequest("COMPLIANCE_COMPLETED", "evidence", null), "tok-1"));

        assertEquals(409, error.statusCode());
        assertTrue(error.userMessage().contains("COMPLIANCE_VERIFIED"));
    }

    @Test
    void forbiddenIsSurfacedAsApiException() {
        responseStatus = 403;
        responseBody = "{\"title\":\"Access Denied\",\"status\":403,\"detail\":\"Missing authority\"}";

        ApiException error = assertThrows(ApiException.class,
                () -> api.reviveCase(7L, new ReviveCaseRequest("order"), "tok-1"));

        assertEquals(403, error.statusCode());
        assertFalse(error.isUnauthorized());
    }

    @Test
    void missingCaseIsSurfacedAsNotFound() {
        responseStatus = 404;
        responseBody = "{\"title\":\"Not Found\",\"status\":404,\"detail\":\"Case 7 was not found\"}";

        ApiException error = assertThrows(ApiException.class,
                () -> api.closeCase(7L, new CloseCaseRequest("STAYED_ON_APPEAL", "order", null), "tok-1"));

        assertEquals(404, error.statusCode());
    }

    @Test
    void unauthorizedIsFlaggedForSessionReset() {
        responseStatus = 401;
        responseBody = "{\"title\":\"Unauthorized\",\"status\":401,\"detail\":\"Session expired\"}";

        ApiException error = assertThrows(ApiException.class,
                () -> api.reviveCase(7L, new ReviveCaseRequest("order"), "tok-1"));

        assertTrue(error.isUnauthorized());
    }
}
