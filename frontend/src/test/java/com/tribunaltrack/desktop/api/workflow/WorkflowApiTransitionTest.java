package com.tribunaltrack.desktop.api.workflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.workflow.dto.TransitionRequest;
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

class WorkflowApiTransitionTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String TRANSITION_PATH = "/api/v1/cases/7/workflow/transitions";
    private static final String ACCEPTED_JSON = "{\"caseId\":7,\"status\":\"FAR_FILED\"}";

    private HttpServer server;
    private WorkflowApi api;
    private final AtomicReference<String> method = new AtomicReference<>();
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private volatile int responseStatus = 200;
    private volatile String responseBody = ACCEPTED_JSON;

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
    void transitionPostsJsonWithBearerTokenAndParsesStatus() throws Exception {
        WorkflowStatusRecord result = api.transition(7L, new TransitionRequest("FAR_FILED", null), "tok-1");

        assertEquals("POST", method.get());
        assertEquals(TRANSITION_PATH, path.get());
        assertEquals("Bearer tok-1", authorization.get());
        assertTrue(contentType.get() != null && contentType.get().startsWith("application/json"));

        JsonNode sent = MAPPER.readTree(requestBody.get());
        assertEquals("FAR_FILED", sent.get("targetStatus").asText());
        assertFalse(sent.has("reason"));

        assertEquals(7L, result.caseId());
        assertEquals("FAR_FILED", result.status());
    }

    @Test
    void transitionOmitsBlankReason() throws Exception {
        api.transition(7L, new TransitionRequest("FAR_FILED", "   "), "tok-1");

        JsonNode sent = MAPPER.readTree(requestBody.get());
        assertFalse(sent.has("reason"));
    }

    @Test
    void transitionIncludesReasonWhenPresent() throws Exception {
        api.transition(7L, new TransitionRequest("FAR_FILED", "  DAR filed  "), "tok-1");

        JsonNode sent = MAPPER.readTree(requestBody.get());
        assertEquals("DAR filed", sent.get("reason").asText());
    }

    @Test
    void unknownStatusIsSurfacedAsBadRequest() {
        responseStatus = 400;
        responseBody = "{\"title\":\"Validation Failed\",\"status\":400,"
                + "\"detail\":\"Unknown case status: BOGUS\"}";

        ApiException error = assertThrows(ApiException.class,
                () -> api.transition(7L, new TransitionRequest("BOGUS", null), "tok-1"));

        assertEquals(400, error.statusCode());
        assertEquals("Unknown case status: BOGUS", error.userMessage());
    }

    @Test
    void illegalTransitionIsSurfacedAsConflict() {
        responseStatus = 409;
        responseBody = "{\"title\":\"Workflow Gate Denied\",\"status\":409,"
                + "\"detail\":\"Illegal case transition from REGISTERED to DAR_FILED\"}";

        ApiException error = assertThrows(ApiException.class,
                () -> api.transition(7L, new TransitionRequest("DAR_FILED", null), "tok-1"));

        assertEquals(409, error.statusCode());
        assertEquals("Illegal case transition from REGISTERED to DAR_FILED", error.userMessage());
    }

    @Test
    void forbiddenIsSurfacedAsApiException() {
        responseStatus = 403;
        responseBody = "{\"title\":\"Access Denied\",\"status\":403,\"detail\":\"Missing authority\"}";

        ApiException error = assertThrows(ApiException.class,
                () -> api.transition(7L, new TransitionRequest("FAR_FILED", null), "tok-1"));

        assertEquals(403, error.statusCode());
        assertFalse(error.isUnauthorized());
    }
}
