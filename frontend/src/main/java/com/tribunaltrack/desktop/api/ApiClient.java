package com.tribunaltrack.desktop.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.tribunaltrack.desktop.config.AppConfig;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Thin, dependency-light client over the JDK {@link HttpClient}. All backend communication
 * funnels through here so the base URL, headers, correlation id, multipart encoding and
 * RFC 7807 error handling stay in one place.
 */
public final class ApiClient {

    public static final Duration SERVER_START_TIMEOUT = Duration.ofSeconds(90);

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);
    private static final Duration UPLOAD_TIMEOUT = Duration.ofMinutes(5);
    private static final Duration DOWNLOAD_TIMEOUT = Duration.ofMinutes(2);

    private static final Pattern FILENAME_STAR = Pattern.compile("filename\\*=UTF-8''([^;]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern FILENAME_PLAIN = Pattern.compile("filename=\"?([^\";]+)\"?", Pattern.CASE_INSENSITIVE);

    private final AppConfig config;
    private final HttpClient http;
    private final ObjectMapper mapper;

    public ApiClient(AppConfig config) {
        this(config, JsonMapper.builder()
                .addModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build());
    }

    public ApiClient(AppConfig config, ObjectMapper mapper) {
        this.config = config;
        this.mapper = mapper;
        this.http = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public AppConfig config() {
        return config;
    }

    public <T> T postJson(String path, Object payload, Class<T> responseType, String bearerToken)
            throws ApiException {
        return postJson(path, payload, responseType, bearerToken, REQUEST_TIMEOUT);
    }

    public <T> T postJson(String path, Object payload, Class<T> responseType, String bearerToken,
                          Duration timeout) throws ApiException {
        HttpRequest request = baseRequest(path, bearerToken)
                .header("Content-Type", "application/json")
                .timeout(timeout)
                .POST(HttpRequest.BodyPublishers.ofString(serialize(payload)))
                .build();
        return send(request, responseType);
    }

    public <T> T patchJson(String path, Object payload, Class<T> responseType, String bearerToken)
            throws ApiException {
        HttpRequest request = baseRequest(path, bearerToken)
                .header("Content-Type", "application/json")
                .timeout(REQUEST_TIMEOUT)
                .method("PATCH", HttpRequest.BodyPublishers.ofString(serialize(payload)))
                .build();
        return send(request, responseType);
    }

    public <T> T putJson(String path, Object payload, Class<T> responseType, String bearerToken)
            throws ApiException {
        HttpRequest request = baseRequest(path, bearerToken)
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(serialize(payload))).build();
        return send(request, responseType);
    }

    public <T> T deleteJson(String path, Class<T> responseType, String bearerToken) throws ApiException {
        return send(baseRequest(path, bearerToken).DELETE().build(), responseType);
    }

    /** POST expecting an empty (204) response body. */
    public void postJsonNoContent(String path, Object payload, String bearerToken) throws ApiException {
        HttpRequest request = baseRequest(path, bearerToken)
                .header("Content-Type", "application/json")
                .timeout(REQUEST_TIMEOUT)
                .POST(HttpRequest.BodyPublishers.ofString(serialize(payload)))
                .build();
        send(request, Void.class);
    }

    public <T> T getJson(String path, Class<T> responseType, String bearerToken) throws ApiException {
        HttpRequest request = baseRequest(path, bearerToken)
                .timeout(REQUEST_TIMEOUT)
                .GET()
                .build();
        return send(request, responseType);
    }

    /** POST a {@code multipart/form-data} request (text fields + a single file part). */
    public <T> T postMultipart(String path, Map<String, String> textFields, String fileFieldName,
                               String filename, String contentType, byte[] content,
                               Class<T> responseType, String bearerToken) throws ApiException {
        String boundary = "----TribunalTrackBoundary" + UUID.randomUUID().toString().replace("-", "");
        byte[] body = buildMultipart(boundary, textFields, fileFieldName, filename, contentType, content);

        HttpRequest request = baseRequest(path, bearerToken)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .timeout(UPLOAD_TIMEOUT)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        return send(request, responseType);
    }

    /** GET a binary body (e.g. a document version download). */
    public DownloadedFile getBinary(String path, String bearerToken) throws ApiException {
        HttpRequest request = baseRequest(path, bearerToken)
                .header("Accept", "application/octet-stream, */*")
                .timeout(DOWNLOAD_TIMEOUT)
                .GET()
                .build();

        HttpResponse<byte[]> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw ApiException.transport(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ApiException.transport(e);
        }

        int status = response.statusCode();
        byte[] body = response.body();
        if (status >= 200 && status < 300) {
            String filename = parseFilename(response.headers().firstValue("Content-Disposition").orElse(null));
            String contentType = response.headers().firstValue("Content-Type")
                    .orElse("application/octet-stream");
            return new DownloadedFile(body == null ? new byte[0] : body, filename, contentType);
        }
        String problemText = body == null ? null : new String(body, StandardCharsets.UTF_8);
        throw ApiException.of(status, parseProblem(problemText));
    }

    private HttpRequest.Builder baseRequest(String path, String bearerToken) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(config.resolve(path)))
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json, application/problem+json")
                .header("X-Correlation-Id", UUID.randomUUID().toString());
        if (bearerToken != null && !bearerToken.isBlank()) {
            builder.header("Authorization", "Bearer " + bearerToken);
        }
        return builder;
    }

    private <T> T send(HttpRequest request, Class<T> responseType) throws ApiException {
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw ApiException.transport(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ApiException.transport(e);
        }

        int status = response.statusCode();
        String body = response.body();

        if (status >= 200 && status < 300) {
            if (responseType == Void.class || body == null || body.isBlank()) {
                return null;
            }
            try {
                return mapper.readValue(body, responseType);
            } catch (JsonProcessingException e) {
                throw ApiException.transport(e);
            }
        }

        throw ApiException.of(status, parseProblem(body));
    }

    private static byte[] buildMultipart(String boundary, Map<String, String> textFields,
                                         String fileFieldName, String filename, String contentType,
                                         byte[] content) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Map<String, String> fields = textFields == null ? new LinkedHashMap<>() : textFields;
        for (Map.Entry<String, String> entry : fields.entrySet()) {
            writeUtf8(out, "--" + boundary + "\r\n");
            writeUtf8(out, "Content-Disposition: form-data; name=\"" + entry.getKey() + "\"\r\n\r\n");
            writeUtf8(out, entry.getValue() == null ? "" : entry.getValue());
            writeUtf8(out, "\r\n");
        }
        writeUtf8(out, "--" + boundary + "\r\n");
        writeUtf8(out, "Content-Disposition: form-data; name=\"" + fileFieldName + "\"; filename=\""
                + sanitize(filename) + "\"\r\n");
        writeUtf8(out, "Content-Type: " + (contentType == null || contentType.isBlank()
                ? "application/octet-stream" : contentType) + "\r\n\r\n");
        if (content != null) {
            out.writeBytes(content);
        }
        writeUtf8(out, "\r\n--" + boundary + "--\r\n");
        return out.toByteArray();
    }

    private static void writeUtf8(ByteArrayOutputStream out, String value) {
        out.writeBytes(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String sanitize(String filename) {
        if (filename == null || filename.isBlank()) {
            return "upload";
        }
        return filename.replace("\"", "_").replace("\\", "_");
    }

    private static String parseFilename(String contentDisposition) {
        if (contentDisposition == null || contentDisposition.isBlank()) {
            return null;
        }
        Matcher star = FILENAME_STAR.matcher(contentDisposition);
        if (star.find()) {
            try {
                return URLDecoder.decode(star.group(1), StandardCharsets.UTF_8);
            } catch (IllegalArgumentException ignored) {
                // fall through to the plain filename form
            }
        }
        Matcher plain = FILENAME_PLAIN.matcher(contentDisposition);
        if (plain.find()) {
            return plain.group(1);
        }
        return null;
    }

    private ProblemDetail parseProblem(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            return mapper.readValue(body, ProblemDetail.class);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private String serialize(Object payload) {
        try {
            return mapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Unable to serialize request payload", e);
        }
    }
}
