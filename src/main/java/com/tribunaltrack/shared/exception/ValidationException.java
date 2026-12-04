package com.tribunaltrack.shared.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Field-level or controlled-vocabulary validation failure → HTTP 400 (Blueprint §13).
 *
 * <p>Optionally carries a field→message map surfaced as the RFC 7807 {@code errors}
 * member by the global handler.
 */
public class ValidationException extends DomainException {

    private final Map<String, String> errors;

    public ValidationException(String message) {
        this(message, Collections.emptyMap());
    }

    public ValidationException(String message, Map<String, String> errors) {
        super(400, "Validation Failed", message);
        this.errors = errors == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(errors));
    }

    /** Field name → violation message; empty when not field-scoped. */
    public Map<String, String> errors() {
        return errors;
    }
}
