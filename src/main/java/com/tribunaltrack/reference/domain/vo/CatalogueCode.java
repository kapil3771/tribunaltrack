package com.tribunaltrack.reference.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;
import java.util.regex.Pattern;

/**
 * Deterministic technical identifier for a controlled-vocabulary entry
 * (Blueprint §3: {@code ControlledVocabularyCode}).
 *
 * <p><strong>Technical identifier only.</strong> A code never replaces the
 * authoritative printed label or description, which every catalogue stores
 * verbatim in its own column; codes exist so services and clients can reference
 * a vocabulary entry stably.
 *
 * <p>Format is {@code UPPER_SNAKE_CASE}: uppercase letters and digits separated
 * by single underscores. Blueprint §4 requires {@code code} to be unique within
 * its catalogue.
 */
public record CatalogueCode(String value) {

    private static final Pattern FORMAT = Pattern.compile("^[A-Z0-9]+(?:_[A-Z0-9]+)*$");
    private static final int MAX_LENGTH = 80;

    public CatalogueCode {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Catalogue code is required");
        }
        String normalized = value.trim();
        if (normalized.length() > MAX_LENGTH) {
            throw new ValidationException("Catalogue code must not exceed " + MAX_LENGTH + " characters");
        }
        if (!FORMAT.matcher(normalized).matches()) {
            throw new ValidationException("Catalogue code must be UPPER_SNAKE_CASE: " + value);
        }
        value = normalized;
    }

    public static CatalogueCode of(String value) {
        return new CatalogueCode(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
