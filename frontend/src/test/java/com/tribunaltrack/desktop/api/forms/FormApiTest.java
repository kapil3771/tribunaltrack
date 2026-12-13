package com.tribunaltrack.desktop.api.forms;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import com.tribunaltrack.desktop.api.DownloadedFile;
import com.tribunaltrack.desktop.api.forms.dto.FormRecord;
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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormApiTest {

    private static final String LIST_JSON = "[" +
            "{\"id\":5,\"caseId\":1,\"formNumber\":\"I\",\"status\":\"SUBMITTED\",\"submittedBy\":3," +
            "\"submittedAt\":\"2026-02-05T08:15:00Z\",\"lockedAt\":\"2026-02-05T08:15:00Z\"}," +
            "{\"id\":8,\"caseId\":1,\"formNumber\":\"XI\",\"status\":\"SUBMITTED\",\"submittedBy\":4," +
            "\"submittedAt\":\"2026-03-01T10:00:00Z\",\"lockedAt\":\"2026-03-01T10:00:00Z\"," +
            "\"insurancePolicyId\":7}]";

    private static final String SUBMIT_JSON =
            "{\"id\":9,\"caseId\":1,\"formNumber\":\"I\",\"status\":\"SUBMITTED\",\"submittedBy\":1," +
            "\"submittedAt\":\"2026-04-01T09:00:00Z\",\"lockedAt\":\"2026-04-01T09:00:00Z\"}";

    private static final String VALIDATION_JSON =
            "{\"title\":\"Validation Failed\",\"status\":400,\"detail\":\"Form submission prerequisites are not satisfied\"," +
            "\"errors\":{\"dependency.I\":\"Form I must be submitted first\"}}";

    private static final byte[] PDF_BYTES = "%PDF-1.4 synthetic".getBytes(StandardCharsets.UTF_8);

    private HttpServer server;
    private FormApi api;
    private volatile String lastMethod;
    private volatile String lastPath;
    private volatile String lastBody;
    private volatile String lastAuthorization;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1", this::handle);
        server.start();
        api = new FormApi(new ApiClient(new AppConfig("http://127.0.0.1:" + server.getAddress().getPort())));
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
            case "/api/v1/cases/1/forms" -> respond(exchange, 200, LIST_JSON, "application/json", null);
            case "/api/v1/cases/1/forms/I", "/api/v1/cases/1/forms/XI" ->
                    respond(exchange, 201, SUBMIT_JSON, "application/json", null);
            case "/api/v1/cases/2/forms/II" -> respond(exchange, 400, VALIDATION_JSON, "application/problem+json", null);
            case "/api/v1/forms/5" -> respond(exchange, 200, LIST_JSON.substring(1, LIST_JSON.indexOf("},") + 1),
                    "application/json", null);
            case "/api/v1/forms/5/pdf" -> respond(exchange, 200, null, "application/pdf",
                    "attachment; filename=\"form-I-5.pdf\"");
            default -> respond(exchange, 404,
                    "{\"title\":\"Not Found\",\"status\":404}", "application/problem+json", null);
        }
    }

    private static void respond(HttpExchange exchange, int status, String body, String contentType,
                                String contentDisposition) throws IOException {
        byte[] bytes = body != null ? body.getBytes(StandardCharsets.UTF_8) : PDF_BYTES;
        if (contentType != null) {
            exchange.getResponseHeaders().add("Content-Type", contentType);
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
    void listFormsParsesMetadata() throws Exception {
        List<FormRecord> forms = api.listForms(1L, "token");

        assertEquals(2, forms.size());
        FormRecord first = forms.get(0);
        assertEquals(5L, first.id());
        assertEquals("I", first.formNumber());
        assertEquals("SUBMITTED", first.status());
        assertEquals(3L, first.submittedBy());
        assertEquals(Instant.parse("2026-02-05T08:15:00Z"), first.submittedAt());
        assertEquals(Instant.parse("2026-02-05T08:15:00Z"), first.lockedAt());
        assertNull(first.insurancePolicyId());
        assertEquals(7L, forms.get(1).insurancePolicyId());
        assertEquals("Bearer token", lastAuthorization);
    }

    @Test
    void getFormFetchesSingleSubmission() throws Exception {
        FormRecord record = api.getForm(5L, "token");

        assertEquals("/api/v1/forms/5", lastPath);
        assertEquals("GET", lastMethod);
        assertEquals(5L, record.id());
        assertEquals("I", record.formNumber());
    }

    @Test
    void submitPostsPayloadAndPolicyScope() throws Exception {
        FormRecord saved = api.submit(1L, "I", Map.of("speed", 60, "place", "NH-44"), null, "token");

        assertEquals("/api/v1/cases/1/forms/I", lastPath);
        assertEquals("POST", lastMethod);
        assertTrue(lastBody.contains("\"payload\""));
        assertTrue(lastBody.contains("\"speed\":60"));
        assertTrue(lastBody.contains("\"place\":\"NH-44\""));
        assertTrue(!lastBody.contains("insurancePolicyId"), "null policy scope must be omitted");
        assertEquals(9L, saved.id());
    }

    @Test
    void submitSerialisesInsurancePolicyForFormXi() throws Exception {
        api.submit(1L, "XI", Map.of("decision", "accept"), 7L, "token");

        assertTrue(lastBody.contains("\"insurancePolicyId\":7"));
    }

    @Test
    void validationErrorsAreSurfacedFromProblemDetail() {
        ApiException ex = assertThrows(ApiException.class,
                () -> api.submit(2L, "II", Map.of("x", 1), null, "token"));

        assertEquals(400, ex.statusCode());
        assertEquals("Form I must be submitted first", ex.problem().errors().get("dependency.I"));
    }

    @Test
    void pdfDownloadReturnsBytesAndFilename() throws Exception {
        DownloadedFile pdf = api.getPdf(5L, "token");

        assertArrayEquals(PDF_BYTES, pdf.content());
        assertEquals("application/pdf", pdf.contentType());
        assertEquals("form-I-5.pdf", pdf.filename());
    }
}
