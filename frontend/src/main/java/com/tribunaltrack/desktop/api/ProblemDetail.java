package com.tribunaltrack.desktop.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Collections;
import java.util.Map;

/**
 * RFC 7807 problem payload returned by the backend for error responses
 * ({@code application/problem+json}).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProblemDetail(
        String type,
        String title,
        Integer status,
        String detail,
        String instance,
        String timestamp,
        String traceId,
        @JsonProperty("errors") Map<String, String> errors) {

    public ProblemDetail {
        errors = errors == null ? Collections.emptyMap() : Map.copyOf(errors);
    }

    /** A human-friendly message for display in the UI. */
    public String userMessage() {
        if (detail != null && !detail.isBlank()) {
            return detail;
        }
        if (title != null && !title.isBlank()) {
            return title;
        }
        return "The request could not be completed.";
    }
}
