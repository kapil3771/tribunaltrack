package com.tribunaltrack.identity.infra.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import tools.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

/**
 * Shared writer for RFC 7807 {@code application/problem+json} bodies produced at
 * the security-filter boundary (Blueprint §13/§17), where the
 * {@code @RestControllerAdvice} global handler does not apply. Mirrors the body
 * shape emitted by the global handler.
 */
final class ProblemDetailWriter {

    private static final String PROBLEM_BASE = "https://tribunaltrack.gov.in/problems/";
    private static final String TRACE_ID_KEY = "traceId";

    private final ObjectMapper objectMapper;

    ProblemDetailWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    void write(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String title,
            String detail)
            throws IOException {

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", PROBLEM_BASE + status.value());
        body.put("title", title);
        body.put("status", status.value());
        body.put("detail", detail);
        body.put("instance", URI.create(request.getRequestURI()).toString());
        body.put("timestamp", Instant.now().toString());
        String traceId = MDC.get(TRACE_ID_KEY);
        if (traceId != null) {
            body.put("traceId", traceId);
        }

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), body);
    }
}
