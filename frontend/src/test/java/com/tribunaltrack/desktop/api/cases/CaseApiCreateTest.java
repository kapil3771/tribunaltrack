package com.tribunaltrack.desktop.api.cases;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.cases.dto.CaseRecord;
import com.tribunaltrack.desktop.api.cases.dto.CreateCaseRequest;
import com.tribunaltrack.desktop.config.AppConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CaseApiCreateTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String CREATED_JSON =
            "{\"id\":42,\"firNumber\":\"FIR/2026/0009\",\"firDate\":\"2026-03-01\"," +
            "\"policeStation\":\"Sadar\",\"section\":\"166 MV Act\",\"accidentDate\":\"2026-03-02\"," +
            "\"accidentTime\":\"08:30:00\",\"accidentPlace\":\"NH-44\",\"natureOfAccident\":\"INJURY\"," +
            "\"status\":\"REGISTERED\"}";

    private static final String VALIDATION_PROBLEM =
            "{\"type\":\"about:blank\",\"title\":\"Bad Request\",\"status\":400," +
            "\"detail\":\"Validation failed\",\"errors\":{\"policeStation\":\"policeStation is required\"}}";

    private static final String FORBIDDEN_PROBLEM =
            "{\"type\":\"about:blank\",\"title\":\"Forbidden\",\"status\":403,\"detail\":\"Access Denied\"}";

    private HttpServer server;
    private CaseApi caseApi;
    private final AtomicReference<String> method = new AtomicReference<>();
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private volatile int responseStatus = 201;
    private volatile String responseBody = CREATED_JSON;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/cases", this::handle);
        server.start();

        AppConfig config = new AppConfig("http://127.0.0.1:" + server.getAddress().getPort());
        caseApi = new CaseApi(new ApiClient(config));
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

    private static CreateCaseRequest fullRequest() {
        return new CreateCaseRequest(
                "FIR/2026/0009", LocalDate.of(2026, 3, 1), "Sadar", "166 MV Act",
                LocalDate.of(2026, 3, 2), LocalTime.of(8, 30), "NH-44", "INJURY");
    }

    @Test
    void createCasePostsJsonWithBearerTokenAndParsesCreatedCase() throws Exception {
        CaseRecord created = caseApi.createCase(fullRequest(), "test-token");

        assertEquals("POST", method.get());
        assertEquals("/api/v1/cases", path.get());
        assertEquals("Bearer test-token", authorization.get());
        assertTrue(contentType.get() != null && contentType.get().startsWith("application/json"));

        JsonNode sent = MAPPER.readTree(requestBody.get());
        assertEquals("FIR/2026/0009", sent.get("firNumber").asText());
        assertEquals("Sadar", sent.get("policeStation").asText());
        assertEquals("166 MV Act", sent.get("section").asText());
        assertEquals("2026-03-01", sent.get("firDate").asText());
        assertEquals("2026-03-02", sent.get("accidentDate").asText());
        assertEquals("08:30:00", sent.get("accidentTime").asText());
        assertEquals("NH-44", sent.get("accidentPlace").asText());
        assertEquals("INJURY", sent.get("natureOfAccident").asText());

        assertEquals(42L, created.id());
        assertEquals("REGISTERED", created.status());
        assertEquals("Sadar", created.policeStation());
    }

    @Test
    void createCaseOmitsAbsentOptionalFields() throws Exception {
        CreateCaseRequest minimal = new CreateCaseRequest(
                "FIR/2026/0010", null, "Kotwali", null,
                LocalDate.of(2026, 4, 1), null, null, null);

        caseApi.createCase(minimal, "test-token");

        JsonNode sent = MAPPER.readTree(requestBody.get());
        assertEquals("FIR/2026/0010", sent.get("firNumber").asText());
        assertFalse(sent.has("firDate"));
        assertFalse(sent.has("section"));
        assertFalse(sent.has("accidentTime"));
        assertFalse(sent.has("accidentPlace"));
        assertFalse(sent.has("natureOfAccident"));
    }

    @Test
    void validationFailureIsSurfacedWithProblemDetail() {
        responseStatus = 400;
        responseBody = VALIDATION_PROBLEM;

        ApiException error = assertThrows(ApiException.class,
                () -> caseApi.createCase(fullRequest(), "test-token"));

        assertEquals(400, error.statusCode());
        assertEquals("Validation failed", error.userMessage());
        assertEquals("policeStation is required", error.problem().errors().get("policeStation"));
    }

    @Test
    void authorizationFailureIsSurfacedAsApiException() {
        responseStatus = 403;
        responseBody = FORBIDDEN_PROBLEM;

        ApiException error = assertThrows(ApiException.class,
                () -> caseApi.createCase(fullRequest(), "test-token"));

        assertEquals(403, error.statusCode());
        assertEquals("Access Denied", error.userMessage());
    }
}
