package com.tribunaltrack.desktop.api.workflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.workflow.dto.CreateExtensionRequest;
import com.tribunaltrack.desktop.api.workflow.dto.DecideExtensionRequest;
import com.tribunaltrack.desktop.api.workflow.dto.ExtensionRecord;
import com.tribunaltrack.desktop.config.AppConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkflowApiExtensionTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String EXTENSIONS_PATH = "/api/v1/cases/7/extensions";
    private static final String DECIDE_PATH = "/api/v1/cases/7/extensions/5";
    private static final String CREATED_JSON = "{\"id\":5,\"caseId\":7,\"deadlineId\":4,"
            + "\"milestone\":\"IAR\",\"requestedDate\":\"2026-03-20\",\"justification\":\"outside jurisdiction\","
            + "\"requestedBy\":2,\"requestedAt\":\"2026-02-10T08:15:00Z\",\"status\":\"PENDING\","
            + "\"decisionReason\":null,\"decidedBy\":null,\"decidedAt\":null}";
    private static final String DECIDED_JSON = "{\"id\":5,\"caseId\":7,\"deadlineId\":4,"
            + "\"milestone\":\"IAR\",\"requestedDate\":\"2026-03-20\",\"justification\":\"outside jurisdiction\","
            + "\"requestedBy\":2,\"requestedAt\":\"2026-02-10T08:15:00Z\",\"status\":\"APPROVED\","
            + "\"decisionReason\":\"granted\",\"decidedBy\":3,\"decidedAt\":\"2026-02-11T09:00:00Z\"}";
    private static final String LIST_JSON = "[" + DECIDED_JSON + "]";

    private HttpServer server;
    private WorkflowApi api;
    private final AtomicReference<String> method = new AtomicReference<>();
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private volatile int responseStatus = 200;
    private volatile String responseBody = CREATED_JSON;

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
        if (responseStatus == 201) {
            exchange.getResponseHeaders().add("Location", DECIDE_PATH);
        }
        exchange.sendResponseHeaders(responseStatus, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Test
    void createExtensionPostsJsonWithBearerTokenAndParsesPendingRecord() throws Exception {
        responseStatus = 201;
        responseBody = CREATED_JSON;

        ExtensionRecord result = api.createExtension(7L,
                new CreateExtensionRequest(4L, LocalDate.of(2026, 3, 20), "outside jurisdiction"), "tok-1");

        assertEquals("POST", method.get());
        assertEquals(EXTENSIONS_PATH, path.get());
        assertEquals("Bearer tok-1", authorization.get());
        assertTrue(contentType.get() != null && contentType.get().startsWith("application/json"));

        JsonNode sent = MAPPER.readTree(requestBody.get());
        assertEquals(4L, sent.get("deadlineId").asLong());
        assertEquals("2026-03-20", sent.get("requestedDate").asText());
        assertEquals("outside jurisdiction", sent.get("justification").asText());

        assertEquals(5L, result.id());
        assertEquals("IAR", result.milestone());
        assertEquals("PENDING", result.status());
        assertEquals(LocalDate.of(2026, 3, 20), result.requestedDate());
    }

    @Test
    void createExtensionOmitsBlankJustification() throws Exception {
        responseStatus = 201;
        api.createExtension(7L, new CreateExtensionRequest(4L, LocalDate.of(2026, 3, 20), "   "), "tok-1");

        JsonNode sent = MAPPER.readTree(requestBody.get());
        assertFalse(sent.has("justification"));
    }

    @Test
    void decideExtensionPatchesWithBearerTokenAndParsesDecision() throws Exception {
        responseBody = DECIDED_JSON;

        ExtensionRecord result = api.decideExtension(7L, 5L,
                new DecideExtensionRequest(true, "granted"), "tok-1");

        assertEquals("PATCH", method.get());
        assertEquals(DECIDE_PATH, path.get());
        assertEquals("Bearer tok-1", authorization.get());

        JsonNode sent = MAPPER.readTree(requestBody.get());
        assertTrue(sent.get("approved").asBoolean());
        assertEquals("granted", sent.get("decisionReason").asText());

        assertEquals("APPROVED", result.status());
        assertEquals("granted", result.decisionReason());
    }

    @Test
    void listExtensionsGetsWithBearerTokenAndParsesList() throws Exception {
        responseBody = LIST_JSON;

        List<ExtensionRecord> result = api.listExtensions(7L, "tok-1");

        assertEquals("GET", method.get());
        assertEquals(EXTENSIONS_PATH, path.get());
        assertEquals("Bearer tok-1", authorization.get());
        assertEquals(1, result.size());
        assertEquals("APPROVED", result.get(0).status());
    }

    @Test
    void invalidExtensionRequestIsSurfacedAsBadRequest() {
        responseStatus = 400;
        responseBody = "{\"title\":\"Validation Failed\",\"status\":400,"
                + "\"detail\":\"Only IAR and DAR deadlines may be extended\"}";

        ApiException error = assertThrows(ApiException.class,
                () -> api.createExtension(7L,
                        new CreateExtensionRequest(4L, LocalDate.of(2026, 3, 20), "reason"), "tok-1"));

        assertEquals(400, error.statusCode());
        assertEquals("Only IAR and DAR deadlines may be extended", error.userMessage());
    }

    @Test
    void forbiddenIsSurfacedAsApiException() {
        responseStatus = 403;
        responseBody = "{\"title\":\"Access Denied\",\"status\":403,\"detail\":\"Missing authority\"}";

        ApiException error = assertThrows(ApiException.class,
                () -> api.decideExtension(7L, 5L, new DecideExtensionRequest(true, "granted"), "tok-1"));

        assertEquals(403, error.statusCode());
        assertFalse(error.isUnauthorized());
    }

    @Test
    void missingExtensionIsSurfacedAsNotFound() {
        responseStatus = 404;
        responseBody = "{\"title\":\"Not Found\",\"status\":404,"
                + "\"detail\":\"ExtensionRequest 5 was not found\"}";

        ApiException error = assertThrows(ApiException.class,
                () -> api.decideExtension(7L, 5L, new DecideExtensionRequest(false, "refused"), "tok-1"));

        assertEquals(404, error.statusCode());
        assertTrue(error.userMessage().contains("ExtensionRequest"));
    }
}
