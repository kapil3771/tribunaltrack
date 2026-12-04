package com.tribunaltrack.identity.infra.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Emits an RFC 7807 403 when an authenticated principal lacks the required
 * authority (Blueprint §9 RBAC / §13). Complements the method-security
 * {@code @PreAuthorize} checks.
 */
@Component
public class RfcAccessDeniedHandler implements AccessDeniedHandler {

    private final ProblemDetailWriter writer;

    public RfcAccessDeniedHandler(ObjectMapper objectMapper) {
        this.writer = new ProblemDetailWriter(objectMapper);
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException)
            throws IOException {

        writer.write(
                request,
                response,
                HttpStatus.FORBIDDEN,
                "Access Denied",
                "You do not have permission to perform this action.");
    }
}
