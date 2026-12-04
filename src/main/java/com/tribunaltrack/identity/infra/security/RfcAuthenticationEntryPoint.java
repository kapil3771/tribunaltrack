package com.tribunaltrack.identity.infra.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Emits an RFC 7807 401 for unauthenticated requests to protected resources
 * (Blueprint §9/§13). Runs inside the filter chain, so it writes the body
 * directly rather than delegating to the global handler.
 */
@Component
public class RfcAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ProblemDetailWriter writer;

    public RfcAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.writer = new ProblemDetailWriter(objectMapper);
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException)
            throws IOException {

        writer.write(
                request,
                response,
                HttpStatus.UNAUTHORIZED,
                "Authentication Failed",
                "Authentication is required to access this resource.");
    }
}
