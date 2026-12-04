package com.tribunaltrack.shared.web;

import com.tribunaltrack.shared.exception.TribunalTrackException;
import com.tribunaltrack.shared.exception.ValidationException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Single global handler mapping the exception hierarchy (Blueprint §13) to
 * HTTP status + RFC 7807 {@code application/problem+json} bodies
 * (checklist §17).
 *
 * <p>Body members: {@code type, title, status, detail, instance, timestamp,
 * traceId, errors[]}. The {@code traceId} is read from the MDC key populated by
 * the logging filter/correlation setup so a client-visible error correlates to
 * server logs. Internal exception messages are never leaked for unhandled
 * failures — a generic 500 detail is returned instead.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** MDC key holding the per-request trace/correlation id. */
    static final String TRACE_ID_KEY = "traceId";

    private static final String PROBLEM_BASE = "https://tribunaltrack.gov.in/problems/";

    /** All application exceptions carry their own status and title. */
    @ExceptionHandler(TribunalTrackException.class)
    public ResponseEntity<ProblemDetail> handleApplication(
            TribunalTrackException ex, HttpServletRequest request) {

        HttpStatus status = HttpStatus.valueOf(ex.status());
        ProblemDetail problem = base(status, ex.title(), ex.getMessage(), request);

        if (ex instanceof ValidationException validation && !validation.errors().isEmpty()) {
            problem.setProperty("errors", validation.errors());
        }

        // 4xx are client faults (log at WARN); 5xx are server faults (ERROR).
        if (status.is5xxServerError()) {
            log.error("{} -> {}", ex.getClass().getSimpleName(), status, ex);
        } else {
            log.warn("{} -> {}: {}", ex.getClass().getSimpleName(), status, ex.getMessage());
        }
        return ResponseEntity.status(status).body(problem);
    }

    /** Bean Validation failures on {@code @Valid} request bodies → 400. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleBeanValidation(
            MethodArgumentNotValidException ex, HttpServletRequest request) {

        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(
                    fieldError.getField(),
                    fieldError.getDefaultMessage() == null ? "invalid" : fieldError.getDefaultMessage());
        }
        ProblemDetail problem = base(
                HttpStatus.BAD_REQUEST, "Validation Failed", "Request validation failed", request);
        problem.setProperty("errors", errors);
        log.warn("Bean validation failed on {}: {}", request.getRequestURI(), errors);
        return ResponseEntity.badRequest().body(problem);
    }

    /**
     * Method-security authorization failures ({@code @PreAuthorize}) surface as
     * {@link AccessDeniedException} during controller dispatch, where Spring MVC —
     * not the security filter chain — handles them (Blueprint §9 RBAC / §13). Map
     * to RFC 7807 403 here, mirroring {@code RfcAccessDeniedHandler} which covers
     * the filter-chain path, so the catch-all below cannot mask a denial as 500.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request) {

        ProblemDetail problem = base(
                HttpStatus.FORBIDDEN,
                "Access Denied",
                "You do not have permission to perform this action.",
                request);
        log.warn("Access denied on {}: {}", request.getRequestURI(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
    }

    /** Unknown routes are missing resources, with a safe client-facing 404. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleMissingResource(
            NoResourceFoundException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(base(
                HttpStatus.NOT_FOUND, "Not Found", "The requested resource was not found.", request));
    }

    /** Last-resort handler: never leak internal messages/stack details. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, HttpServletRequest request) {
        ProblemDetail problem = base(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal Server Error",
                "An unexpected error occurred. Reference the traceId when reporting this issue.",
                request);
        log.error("Unhandled exception on {}", request.getRequestURI(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem);
    }

    private ProblemDetail base(
            HttpStatus status, String title, String detail, HttpServletRequest request) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create(PROBLEM_BASE + status.value()));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now().toString());

        String traceId = MDC.get(TRACE_ID_KEY);
        if (traceId != null) {
            problem.setProperty("traceId", traceId);
        }
        return problem;
    }

    /** Retained for callers needing the originating path via {@link WebRequest}. */
    static String pathOf(WebRequest webRequest) {
        if (webRequest instanceof ServletWebRequest servletWebRequest) {
            return servletWebRequest.getRequest().getRequestURI();
        }
        return webRequest.getDescription(false);
    }
}
