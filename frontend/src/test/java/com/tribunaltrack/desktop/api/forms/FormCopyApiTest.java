package com.tribunaltrack.desktop.api.forms;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.forms.dto.CopyRecord;
import com.tribunaltrack.desktop.api.forms.dto.CreateCopyRequest;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormCopyApiTest {

    private static final String COPY_JSON =
            "{\"id\":3,\"formSubmissionId\":5,\"caseId\":1,\"recipientKind\":\"INTERNAL_USER\"," +
            "\"recipientUserId\":9,\"recipientLabel\":\"Insurance Company\",\"status\":\"DELIVERED\"," +
            "\"deliveredAt\":\"2026-05-01T10:00:00Z\",\"acknowledgedAt\":null," +
            "\"formNumber\":\"I\",\"caseReference\":\"FIR/2026/1\",\"submittedBy\":7}";

    private HttpServer server;
    private FormCopyApi api;
    private volatile String lastMethod;
    private volatile String lastPath;
    private volatile String lastBody;
    private volatile String lastAuthorization;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1", this::handle);
        server.start();
        api = new FormCopyApi(new ApiClient(new AppConfig("http://127.0.0.1:" + server.getAddress().getPort())));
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

        switch (lastPath) {
            case "/api/v1/forms/5/copies" -> {
                if ("POST".equals(lastMethod)) {
                    respond(exchange, 201, COPY_JSON);
                } else {
                    respond(exchange, 200, "[" + COPY_JSON + "]");
                }
            }
            case "/api/v1/copies/me" -> respond(exchange, 200, "[" + COPY_JSON + "]");
            case "/api/v1/copies/3/acknowledge" -> respond(exchange, 200, COPY_JSON);
            case "/api/v1/copies/3/pdf" -> respondBytes(exchange, 200,
                    "%PDF-1.7 copy".getBytes(StandardCharsets.UTF_8), "application/pdf");
            case "/api/v1/forms/404/copies" -> respond(exchange, 403,
                    "{\"title\":\"Forbidden\",\"status\":403,\"detail\":\"not authorized\"}");
            default -> respond(exchange, 404, "{\"title\":\"Not Found\",\"status\":404}");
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

    private static void respondBytes(HttpExchange exchange, int status, byte[] bytes, String type)
            throws IOException {
        exchange.getResponseHeaders().add("Content-Type", type);
        exchange.getResponseHeaders().add("Content-Disposition", "attachment; filename=\"copy.pdf\"");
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
    void listForSubmissionParsesCopiesWithBearerToken() throws Exception {
        List<CopyRecord> copies = api.listForSubmission(5L, "token");

        assertEquals("/api/v1/forms/5/copies", lastPath);
        assertEquals("GET", lastMethod);
        assertEquals("Bearer token", lastAuthorization);
        assertEquals(1, copies.size());
        CopyRecord copy = copies.get(0);
        assertEquals(3L, copy.id());
        assertEquals("INTERNAL_USER", copy.recipientKind());
        assertEquals(9L, copy.recipientUserId());
        assertEquals("DELIVERED", copy.status());
        assertNull(copy.acknowledgedAt());
        assertEquals("I", copy.formNumber());
        assertEquals("FIR/2026/1", copy.caseReference());
        assertEquals(7L, copy.submittedBy());
    }

    @Test
    void listMineUsesRecipientScopedEndpoint() throws Exception {
        List<CopyRecord> copies = api.listMine("token");

        assertEquals("/api/v1/copies/me", lastPath);
        assertEquals(1, copies.size());
    }

    @Test
    void copyPdfDownloadsThroughTheCopyScopedEndpoint() throws Exception {
        var file = api.getPdf(3L, "token");

        assertEquals("/api/v1/copies/3/pdf", lastPath);
        assertEquals("GET", lastMethod);
        assertEquals("Bearer token", lastAuthorization);
        assertEquals("%PDF-1.7 copy", new String(file.content(), StandardCharsets.UTF_8));
        assertEquals("copy.pdf", file.filename());
    }

    @Test
    void routeInternalCopyPostsKindUserAndLabel() throws Exception {
        CopyRecord saved = api.route(5L, CreateCopyRequest.internal(9L, "Insurance Company"), "token");

        assertEquals("/api/v1/forms/5/copies", lastPath);
        assertEquals("POST", lastMethod);
        assertTrue(lastBody.contains("\"recipientKind\":\"INTERNAL_USER\""));
        assertTrue(lastBody.contains("\"recipientUserId\":9"));
        assertTrue(lastBody.contains("\"recipientLabel\":\"Insurance Company\""));
        assertEquals(3L, saved.id());
    }

    @Test
    void routeExternalCopyOmitsUser() throws Exception {
        api.route(5L, CreateCopyRequest.external("Child Welfare Committee"), "token");

        assertTrue(lastBody.contains("\"recipientKind\":\"EXTERNAL_PARTY\""));
        assertTrue(lastBody.contains("\"recipientUserId\":null"));
        assertTrue(lastBody.contains("Child Welfare Committee"));
    }

    @Test
    void acknowledgePatchesRecipientScopedEndpoint() throws Exception {
        CopyRecord acked = api.acknowledge(3L, "token");

        assertEquals("/api/v1/copies/3/acknowledge", lastPath);
        assertEquals("PATCH", lastMethod);
        assertEquals(3L, acked.id());
    }

    @Test
    void forbiddenIsSurfacedAsApiException() {
        ApiException ex = assertThrows(ApiException.class, () -> api.listForSubmission(404L, "token"));
        assertEquals(403, ex.statusCode());
    }
}
