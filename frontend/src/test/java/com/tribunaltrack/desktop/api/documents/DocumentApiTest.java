package com.tribunaltrack.desktop.api.documents;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.DownloadedFile;
import com.tribunaltrack.desktop.api.documents.dto.DocumentRecord;
import com.tribunaltrack.desktop.api.documents.dto.DocumentVersionRecord;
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
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentApiTest {

    private static final String LIST_JSON = "[" +
            "{\"id\":11,\"caseId\":1,\"category\":\"FIR_COPY\",\"title\":\"FIR copy\"," +
            "\"status\":\"AVAILABLE\",\"latestVersionNumber\":2,\"createdAt\":\"2026-02-01T09:30:00Z\"," +
            "\"visibility\":\"OWNER_OVERSIGHT_ONLY\"}," +
            "{\"id\":12,\"caseId\":1,\"category\":\"PHOTOGRAPH\",\"title\":\"Spot photo\"," +
            "\"status\":\"AVAILABLE\",\"latestVersionNumber\":1,\"createdAt\":\"2026-02-02T10:00:00Z\"," +
            "\"visibility\":\"ASSIGNED_INSURER_POLICY\",\"insurancePolicyId\":7}]";

    private static final String VERSIONS_JSON = "[" +
            "{\"id\":101,\"documentId\":11,\"versionNumber\":1,\"originalFilename\":\"fir.pdf\"," +
            "\"mimeType\":\"application/pdf\",\"sizeBytes\":1234,\"sha256Hash\":\"abc123\"," +
            "\"uploadedBy\":1,\"uploadedAt\":\"2026-02-01T09:30:00Z\"}," +
            "{\"id\":102,\"documentId\":11,\"versionNumber\":2,\"originalFilename\":\"fir-v2.pdf\"," +
            "\"mimeType\":\"application/pdf\",\"sizeBytes\":2048,\"sha256Hash\":\"def456\"," +
            "\"uploadedBy\":1,\"uploadedAt\":\"2026-02-03T11:00:00Z\"}]";

    private static final String UPLOAD_JSON =
            "{\"id\":201,\"documentId\":11,\"versionNumber\":1,\"originalFilename\":\"scan.png\"," +
            "\"mimeType\":\"image/png\",\"sizeBytes\":8,\"sha256Hash\":\"deadbeef\"," +
            "\"uploadedBy\":1,\"uploadedAt\":\"2026-02-04T12:00:00Z\"}";

    private static final String PROBLEM_JSON =
            "{\"title\":\"Forbidden\",\"status\":403,\"detail\":\"Missing authority\"}";

    private static final byte[] BINARY = new byte[] {(byte) 0x89, 'P', 'N', 'G', 0, 1, 2, 3};

    private HttpServer server;
    private DocumentApi api;
    private volatile String lastRequestBody;
    private volatile String lastContentType;
    private volatile String lastAuthorization;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1", this::handle);
        server.start();
        AppConfig config = new AppConfig("http://127.0.0.1:" + server.getAddress().getPort());
        api = new DocumentApi(new ApiClient(config));
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        lastAuthorization = exchange.getRequestHeaders().getFirst("Authorization");
        lastContentType = exchange.getRequestHeaders().getFirst("Content-Type");
        lastRequestBody = new String(readAll(exchange.getRequestBody()), StandardCharsets.ISO_8859_1);
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        if (path.equals("/api/v1/cases/1/documents") && method.equals("GET")) {
            respond(exchange, 200, LIST_JSON, null, null);
        } else if (path.equals("/api/v1/cases/1/documents") && method.equals("POST")) {
            respond(exchange, 200, UPLOAD_JSON, null, null);
        } else if (path.equals("/api/v1/documents/11/versions") && method.equals("GET")) {
            respond(exchange, 200, VERSIONS_JSON, null, null);
        } else if (path.equals("/api/v1/documents/11/versions") && method.equals("POST")) {
            respond(exchange, 200, UPLOAD_JSON, null, null);
        } else if (path.equals("/api/v1/documents/11/versions/2/download")) {
            respond(exchange, 200, null, BINARY,
                    "attachment; filename*=UTF-8''fir%20v2.pdf");
        } else {
            respond(exchange, 403, PROBLEM_JSON, null, null);
        }
    }

    private static void respond(HttpExchange exchange, int status, String body, byte[] raw,
                                String contentDisposition) throws IOException {
        byte[] bytes = raw != null ? raw : (body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8));
        if (body != null) {
            exchange.getResponseHeaders().add("Content-Type", "application/json");
        } else if (raw != null) {
            exchange.getResponseHeaders().add("Content-Type", "application/pdf");
        }
        if (contentDisposition != null) {
            exchange.getResponseHeaders().add("Content-Disposition", contentDisposition);
        }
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
    void listDocumentsParsesEveryField() throws Exception {
        List<DocumentRecord> records = api.listDocuments(1L, "token");

        assertEquals(2, records.size());
        DocumentRecord first = records.get(0);
        assertEquals(11L, first.id());
        assertEquals(1L, first.caseId());
        assertEquals("FIR_COPY", first.category());
        assertEquals("FIR copy", first.title());
        assertEquals("AVAILABLE", first.status());
        assertEquals(2, first.latestVersionNumber());
        assertEquals(Instant.parse("2026-02-01T09:30:00Z"), first.createdAt());
        assertEquals("OWNER_OVERSIGHT_ONLY", first.visibility());
        assertEquals(7L, records.get(1).insurancePolicyId());
        assertEquals("Bearer token", lastAuthorization);
    }

    @Test
    void listVersionsParsesEveryField() throws Exception {
        List<DocumentVersionRecord> versions = api.listVersions(11L, "token");

        assertEquals(2, versions.size());
        DocumentVersionRecord first = versions.get(0);
        assertEquals(101L, first.id());
        assertEquals(11L, first.documentId());
        assertEquals(1, first.versionNumber());
        assertEquals("fir.pdf", first.originalFilename());
        assertEquals("application/pdf", first.mimeType());
        assertEquals(1234L, first.sizeBytes());
        assertEquals("abc123", first.sha256Hash());
        assertEquals(1L, first.uploadedBy());
        assertEquals(Instant.parse("2026-02-01T09:30:00Z"), first.uploadedAt());
    }

    @Test
    void uploadSendsMultipartWithMetadataAndBytes() throws Exception {
        byte[] content = new byte[] {(byte) 0x89, 'P', 'N', 'G', 0, 1, 2, 3};
        DocumentVersionRecord version = api.upload(1L, "PHOTOGRAPH", "Spot photo",
                "scan.png", "image/png", content, "token");

        assertEquals(1, version.versionNumber());
        assertTrue(lastContentType.startsWith("multipart/form-data; boundary="));
        assertTrue(lastRequestBody.contains("name=\"category\""));
        assertTrue(lastRequestBody.contains("PHOTOGRAPH"));
        assertTrue(lastRequestBody.contains("name=\"title\""));
        assertTrue(lastRequestBody.contains("Spot photo"));
        assertTrue(lastRequestBody.contains("name=\"file\""));
        assertTrue(lastRequestBody.contains("filename=\"scan.png\""));
        assertTrue(lastRequestBody.contains("Content-Type: image/png"));
        assertTrue(lastRequestBody.contains(new String(content, StandardCharsets.ISO_8859_1)));
    }

    @Test
    void uploadVersionSendsOnlyFilePart() throws Exception {
        api.uploadVersion(11L, "scan.png", "image/png", new byte[] {1, 2, 3}, "token");

        assertTrue(lastRequestBody.contains("name=\"file\""));
        assertTrue(lastRequestBody.contains("filename=\"scan.png\""));
    }

    @Test
    void downloadReturnsBytesAndParsedFilename() throws Exception {
        DownloadedFile file = api.download(11L, 2, "token");

        assertArrayEquals(BINARY, file.content());
        assertEquals("fir v2.pdf", file.filename());
        assertEquals("application/pdf", file.contentType());
    }

    @Test
    void unauthorizedIsReportedAsApiException() {
        ApiException ex = assertThrows(ApiException.class, () -> api.download(99L, 1, "token"));
        assertEquals(403, ex.statusCode());
    }
}
