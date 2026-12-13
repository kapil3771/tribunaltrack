package com.tribunaltrack.desktop.api.cases;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.cases.dto.CreateStakeholderRequest;
import com.tribunaltrack.desktop.api.cases.dto.PersonRecord;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Stakeholder registration/verification bindings: paths, bearer token, JSON body and errors. */
class CaseApiStakeholderTest {

    private static final String UNVERIFIED_JSON =
            "{\"id\":44,\"caseId\":5,\"name\":\"Bala Rao\",\"address\":null,\"mobile\":\"9800000001\","
                    + "\"email\":null,\"aadhaarMasked\":\"XXXX-XXXX-1234\",\"pan\":null,"
                    + "\"verificationStatus\":\"UNVERIFIED\",\"verifiedAt\":null}";
    private static final String VERIFIED_JSON =
            "{\"id\":44,\"caseId\":5,\"name\":\"Bala Rao\",\"address\":null,\"mobile\":\"9800000001\","
                    + "\"email\":null,\"aadhaarMasked\":\"XXXX-XXXX-1234\",\"pan\":null,"
                    + "\"verificationStatus\":\"VERIFIED\",\"verifiedAt\":\"2026-06-01T09:00:00Z\"}";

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

        if ("/api/v1/cases/5/stakeholders".equals(lastPath) && "POST".equals(lastMethod)) {
            respond(exchange, 201, UNVERIFIED_JSON);
        } else if ("/api/v1/cases/5/stakeholders/persons/44/verify".equals(lastPath)) {
            respond(exchange, 200, VERIFIED_JSON);
        } else if ("/api/v1/cases/9/stakeholders/persons/44/verify".equals(lastPath)) {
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
    void createStakeholderPostsDetailsAndReturnsUnverifiedRecord() throws Exception {
        PersonRecord created = api.createStakeholder(5L, new CreateStakeholderRequest(
                "OWNER", "Bala Rao", null, "9800000001", null, "123456789012", null), "token");

        assertEquals("/api/v1/cases/5/stakeholders", lastPath);
        assertEquals("POST", lastMethod);
        assertEquals("Bearer token", lastAuthorization);
        assertTrue(lastBody.contains("\"role\":\"OWNER\""));
        assertTrue(lastBody.contains("\"name\":\"Bala Rao\""));
        assertTrue(lastBody.contains("\"aadhaar\":\"123456789012\""));
        assertEquals(44L, created.id());
        assertEquals("UNVERIFIED", created.verificationStatus());
        assertFalse(created.isVerified());
        assertNotNull(created.aadhaarMasked());
    }

    @Test
    void verifyPersonPostsToCaseScopedPath() throws Exception {
        PersonRecord verified = api.verifyPerson(5L, 44L, "token");

        assertEquals("/api/v1/cases/5/stakeholders/persons/44/verify", lastPath);
        assertEquals("POST", lastMethod);
        assertEquals("Bearer token", lastAuthorization);
        assertTrue(verified.isVerified());
        assertEquals("VERIFIED", verified.verificationStatus());
        assertNotNull(verified.verifiedAt());
    }

    @Test
    void verifyOutsideAuthorizedCaseSurfacesForbidden() {
        ApiException error = assertThrows(ApiException.class,
                () -> api.verifyPerson(9L, 44L, "token"));

        assertEquals(403, error.statusCode());
    }
}
