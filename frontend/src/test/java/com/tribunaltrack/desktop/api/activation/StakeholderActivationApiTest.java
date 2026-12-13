package com.tribunaltrack.desktop.api.activation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.config.AppConfig;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Activation bindings: authenticated issue, public exchange, and exact request bodies. */
class StakeholderActivationApiTest {

    private static final String ISSUED_JSON = "{\"activationId\":7,\"code\":\"one-time-code\","
            + "\"username\":\"owner.one\",\"participantRole\":\"OWNER\",\"caseId\":5,"
            + "\"personId\":9,\"expiresAt\":\"2026-10-20T10:00:00Z\"}";
    private static final String ACTIVATED_JSON = "{\"userId\":30,\"username\":\"owner.one\","
            + "\"participantRole\":\"OWNER\",\"caseId\":5}";

    private HttpServer server;
    private StakeholderActivationApi api;
    private volatile String lastMethod;
    private volatile String lastPath;
    private volatile String lastBody;
    private volatile String lastAuthorization;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1", this::handle);
        server.start();
        api = new StakeholderActivationApi(new ApiClient(
                new AppConfig("http://127.0.0.1:" + server.getAddress().getPort())));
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
        if ("/api/v1/cases/5/stakeholder-activations".equals(lastPath)) {
            respond(exchange, 200, ISSUED_JSON);
        } else if ("/api/v1/stakeholder-activations/activate".equals(lastPath)) {
            respond(exchange, 200, ACTIVATED_JSON);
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
        in.transferTo(out);
        return out.toByteArray();
    }

    @Test
    void staffIssueCarriesBearerTokenRecordAndUsername() throws Exception {
        var issued = api.initiate(5L, 9L, "owner.one", "token");

        assertEquals("/api/v1/cases/5/stakeholder-activations", lastPath);
        assertEquals("POST", lastMethod);
        assertEquals("Bearer token", lastAuthorization);
        assertTrue(lastBody.contains("\"personId\":9"));
        assertTrue(lastBody.contains("\"username\":\"owner.one\""));
        assertEquals("one-time-code", issued.code());
        assertEquals("OWNER", issued.participantRole());
    }

    @Test
    void activationIsPublicAndSendsNoBearerToken() throws Exception {
        var activated = api.activate("one-time-code", "Owner-pass-123!");

        assertEquals("/api/v1/stakeholder-activations/activate", lastPath);
        assertNull(lastAuthorization);
        assertTrue(lastBody.contains("\"code\":\"one-time-code\""));
        assertEquals(30L, activated.userId());
        assertEquals("owner.one", activated.username());
    }
}
