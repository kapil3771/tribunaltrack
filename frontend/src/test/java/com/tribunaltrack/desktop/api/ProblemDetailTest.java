package com.tribunaltrack.desktop.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProblemDetailTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void parsesRfc7807ProblemWithFieldErrors() throws Exception {
        String json = "{\"type\":\"about:blank\",\"title\":\"Validation failed\",\"status\":400,"
                + "\"detail\":\"username is required\",\"traceId\":\"abc-123\","
                + "\"errors\":{\"username\":\"must not be blank\"}}";

        ProblemDetail problem = mapper.readValue(json, ProblemDetail.class);

        assertEquals(400, problem.status());
        assertEquals("username is required", problem.userMessage());
        assertEquals("abc-123", problem.traceId());
        assertTrue(problem.errors().containsKey("username"));
    }

    @Test
    void defaultsErrorsToEmptyAndFallsBackToTitle() throws Exception {
        ProblemDetail problem = mapper.readValue(
                "{\"title\":\"Unauthorized\",\"status\":401}", ProblemDetail.class);

        assertTrue(problem.errors().isEmpty());
        assertEquals("Unauthorized", problem.userMessage());
        assertFalse(problem.userMessage().isBlank());
    }
}
