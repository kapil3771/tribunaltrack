package com.tribunaltrack.desktop.api.cases;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.cases.dto.CreateParticipantRequest;
import com.tribunaltrack.desktop.api.cases.dto.ParticipantRecord;
import com.tribunaltrack.desktop.config.AppConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Participant assignment bindings: authenticated POST, bearer token, JSON body, errors. */
class CaseApiParticipantTest {

    private static final String PARTICIPANT_JSON =
            "{\"id\":11,\"caseId\":5,\"userId\":30,\"participantRole\":\"OWNER\"," +
            "\"insurancePolicyId\":null,\"personId\":44,\"verificationStatus\":\"VERIFIED\",\"assignedBy\":2," +
            "\"assignedAt\":\"2026-06-01T09:00:00Z\",\"revokedAt\":null,\"active\":true}";

    private HttpServer server;
    private CaseApi api;
    private volatile String lastMethod;
    private volatile String lastPath;
    private volatile String lastBody;
    private volatile String lastAuthorization;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1", this::handle);
        server.start();
        api = new CaseApi(new ApiClient(new AppConfig("http://127.0.0.1:" + server.getAddress().getPort())));
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        lastMethod = exchange.getRequestMethod();
        lastPath = exchange.getRequestURI().getPath();
        lastAuthorization = exchange.getRequestHeaders().getFirst("Authorization");
        lastBody = new String(readAll(exchange.getRequestBody()), StandardCharsets.UTF_8);

        if ("/api/v1/cases/5/participants".equals(lastPath)) {
            if ("POST".equals(lastMethod)) {
                respond(exchange, 201, PARTICIPANT_JSON);
            } else {
                respond(exchange, 200, "[" + PARTICIPANT_JSON + "]");
            }
        } else if ("/api/v1/cases/5/participants/assignable-accounts".equals(lastPath)) {
            respond(exchange, 200, "[{\"userId\":30,\"username\":\"insurer\","
                    + "\"displayName\":\"Insurance Officer\",\"role\":\"INSURANCE_OFFICER\"}]");
        } else if ("/api/v1/cases/5/insurance".equals(lastPath)) {
            respond(exchange, 200, "[{\"id\":7,\"caseId\":5,\"policyNumber\":\"POL-7\","
                    + "\"insurerName\":\"Test Insurer\"}]");
        } else if ("/api/v1/cases/9/participants".equals(lastPath)) {
            respond(exchange, 403, "{\"title\":\"Forbidden\",\"status\":403}");
        } else {
            respond(exchange, 404, "{\"title\":\"Not Found\",\"status\":404}");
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

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    @Test
    void listParticipantsUsesBearerToken() throws Exception {
        List<ParticipantRecord> participants = api.listParticipants(5L, "token");

        assertEquals("/api/v1/cases/5/participants", lastPath);
        assertEquals("GET", lastMethod);
        assertEquals("Bearer token", lastAuthorization);
        assertEquals(1, participants.size());
        assertEquals("OWNER", participants.get(0).participantRole());
        assertEquals(30L, participants.get(0).userId());
        assertEquals(44L, participants.get(0).personId());
        assertEquals("VERIFIED", participants.get(0).verificationStatus());
        assertTrue(participants.get(0).active());
    }

    @Test
    void insurerAssignmentUsesTheSelectedAccountAndCasePolicy() throws Exception {
        var accounts = api.listAssignableAccounts(5L, "token");
        assertEquals("/api/v1/cases/5/participants/assignable-accounts", lastPath);
        assertEquals("Bearer token", lastAuthorization);
        assertEquals("INSURANCE_OFFICER", accounts.get(0).role());
        var policies = api.listInsurancePolicies(5L, "token");
        assertEquals("/api/v1/cases/5/insurance", lastPath);
        assertEquals(5L, policies.get(0).caseId());
        api.assignParticipant(5L, new CreateParticipantRequest(
                accounts.get(0).userId(), "INSURER", policies.get(0).id(), null), "token");
        assertTrue(lastBody.contains("\"insurancePolicyId\":7"));
        assertTrue(lastBody.contains("\"participantRole\":\"INSURER\""));
        assertTrue(lastBody.contains("\"userId\":30"));
    }

    @Test
    void assignParticipantPostsUserAndRole() throws Exception {
        ParticipantRecord saved = api.assignParticipant(5L,
                CreateParticipantRequest.stakeholder(30L, "OWNER"), "token");

        assertEquals("/api/v1/cases/5/participants", lastPath);
        assertEquals("POST", lastMethod);
        assertEquals("Bearer token", lastAuthorization);
        assertTrue(lastBody.contains("\"userId\":30"));
        assertTrue(lastBody.contains("\"participantRole\":\"OWNER\""));
        assertEquals(11L, saved.id());
        assertEquals("OWNER", saved.participantRole());
    }

    @Test
    void forbiddenAssignmentIsSurfaced() {
        ApiException ex = assertThrows(ApiException.class,
                () -> api.assignParticipant(9L,
                        CreateParticipantRequest.stakeholder(30L, "CLAIMANT"), "token"));
        assertEquals(403, ex.statusCode());
    }

    @Test
    void verifiedAssignmentBindsTheStakeholderRecord() throws Exception {
        ParticipantRecord saved = api.assignParticipant(5L,
                CreateParticipantRequest.stakeholder(30L, "OWNER", 44L), "token");

        assertTrue(lastBody.contains("\"personId\":44"));
        assertEquals(44L, saved.personId());
        assertEquals("VERIFIED", saved.verificationStatus());
    }
}
